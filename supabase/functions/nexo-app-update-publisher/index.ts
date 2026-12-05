import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const BUCKET = "nexo-app-updates";
const REPOSITORY = "djashiq94/NEXO-Android";
const WORKFLOW_ID = 430591660;
const PACKAGE_NAME = "com.nexo.community";
const BASE_VERSION_NAME = "0.2.3";
// Leave headroom below the Free-plan 50 MB global upload ceiling.
const MAX_APK_BYTES = 49_000_000;
const ALLOWED_ABIS = ["arm64-v8a", "armeabi-v7a", "x86", "x86_64"] as const;

type AbiName = typeof ALLOWED_ABIS[number];
type VariantInput = {
  abi: AbiName;
  sha256: string;
  size_bytes: number;
};

const supabase = createClient(SUPABASE_URL, SERVICE_ROLE_KEY, {
  auth: { persistSession: false, autoRefreshToken: false },
});

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-github-actions-token",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function reply(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json; charset=utf-8" },
  });
}

function absoluteSignedUrl(value: string): string {
  if (value.startsWith("https://")) return value;
  if (value.startsWith("/storage/v1/")) return SUPABASE_URL + value;
  if (value.startsWith("/")) return SUPABASE_URL + "/storage/v1" + value;
  return new URL(value, SUPABASE_URL + "/storage/v1/").toString();
}

function parseVariants(value: unknown): VariantInput[] {
  if (!Array.isArray(value)) throw new Error("APK variants are required.");
  const byAbi = new Map<string, VariantInput>();

  for (const item of value) {
    const abi = String(item?.abi ?? "");
    const sha256 = String(item?.sha256 ?? "").toLowerCase();
    const sizeBytes = Number(item?.size_bytes);

    if (!ALLOWED_ABIS.includes(abi as AbiName)) {
      throw new Error("An APK variant uses an unsupported device architecture.");
    }
    if (byAbi.has(abi)) throw new Error("Duplicate APK architecture.");
    if (!/^[a-f0-9]{64}$/.test(sha256)) {
      throw new Error("An APK variant has an invalid SHA-256 checksum.");
    }
    if (!Number.isSafeInteger(sizeBytes) || sizeBytes <= 0 || sizeBytes > MAX_APK_BYTES) {
      throw new Error("An APK variant exceeds the 49 MB publication limit.");
    }
    byAbi.set(abi, { abi: abi as AbiName, sha256, size_bytes: sizeBytes });
  }

  if (byAbi.size !== ALLOWED_ABIS.length) {
    throw new Error("The build must include all four supported Android ABI variants.");
  }
  return ALLOWED_ABIS.map((abi) => byAbi.get(abi)!);
}

async function validateGitHubRun(token: string, runId: number, versionCode: number) {
  if (!Number.isSafeInteger(runId) || runId <= 0) {
    throw new Error("Invalid GitHub Actions run ID.");
  }
  // Android's application versionCode is a signed 32-bit integer. NEXO now
  // uses a date-based monotonically increasing release sequence rather than
  // equating the Android version code with GitHub's much smaller run number.
  if (!Number.isSafeInteger(versionCode) || versionCode <= 0 || versionCode > 2_100_000_000) {
    throw new Error("Invalid Android application version code.");
  }

  const response = await fetch(
    `https://api.github.com/repos/${REPOSITORY}/actions/runs/${runId}`,
    {
      headers: {
        Authorization: `Bearer ${token}`,
        Accept: "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28",
        "User-Agent": "NEXO-App-Update-Publisher",
      },
    },
  );

  if (!response.ok) {
    throw new Error("GitHub could not verify this build's repository access.");
  }

  const run = await response.json();

  if (
    run.repository?.full_name !== REPOSITORY ||
    run.workflow_id !== WORKFLOW_ID ||
    run.head_branch !== "main" ||
    run.status !== "in_progress" ||
    !["push", "workflow_dispatch"].includes(run.event) ||
    !Number.isSafeInteger(run.run_number) ||
    run.run_number <= 0 ||
    !/^[a-f0-9]{40}$/i.test(run.head_sha)
  ) {
    throw new Error("This is not an active NEXO main-branch release build.");
  }

  return run;
}

async function validateCodespacesBuild(token: string, buildSha: string, versionCode: number) {
  if (!/^[a-f0-9]{40}$/i.test(buildSha)) {
    throw new Error("Invalid Codespaces source commit.");
  }
  if (!Number.isSafeInteger(versionCode) || versionCode <= 0 || versionCode > 2_100_000_000) {
    throw new Error("Invalid Android application version code.");
  }

  const headers = {
    Authorization: `Bearer ${token}`,
    Accept: "application/vnd.github+json",
    "X-GitHub-Api-Version": "2022-11-28",
    "User-Agent": "NEXO-Codespaces-App-Update-Publisher",
  };

  const userResponse = await fetch("https://api.github.com/user", { headers });
  if (!userResponse.ok) {
    throw new Error("GitHub could not authenticate the Codespaces publisher.");
  }
  const user = await userResponse.json();

  const repositoryResponse = await fetch(
    `https://api.github.com/repos/${REPOSITORY}`,
    { headers },
  );
  if (!repositoryResponse.ok) {
    throw new Error("The authenticated GitHub account cannot read the private NEXO repository.");
  }
  const repository = await repositoryResponse.json();

  if (
    repository.full_name !== REPOSITORY ||
    repository.private !== true ||
    !(repository.permissions?.push === true || repository.permissions?.admin === true)
  ) {
    throw new Error("The Codespaces publisher requires write access to the private NEXO repository.");
  }

  const mainResponse = await fetch(
    `https://api.github.com/repos/${REPOSITORY}/git/ref/heads/main`,
    { headers },
  );
  if (!mainResponse.ok) {
    throw new Error("GitHub could not verify the current NEXO main branch.");
  }
  const mainRef = await mainResponse.json();
  if (mainRef.object?.sha?.toLowerCase() !== buildSha.toLowerCase()) {
    throw new Error("This Codespaces build is not from the current main branch. Pull main and rebuild.");
  }

  return { login: String(user.login ?? ""), id: Number(user.id ?? 0) };
}

async function getLatestVersionCode(): Promise<number> {
  const { data: objects, error: listError } = await supabase.storage
    .from(BUCKET)
    .list("", { limit: 10, search: "latest.json" });

  if (listError) {
    throw new Error(`Could not list NEXO update objects: ${listError.message}`);
  }

  const latestObject = objects?.find(
    (item) => item.name === "latest.json" && item.id !== null,
  );
  if (!latestObject) return 0;

  const { data: manifestBlob, error: downloadError } = await supabase.storage
    .from(BUCKET)
    .download("latest.json");

  if (downloadError || !manifestBlob) {
    throw new Error(
      `Could not read the current NEXO update manifest: ${downloadError?.message ?? "empty response"}`,
    );
  }

  let manifest: Record<string, unknown>;
  try {
    manifest = JSON.parse(await manifestBlob.text());
  } catch {
    throw new Error("The current NEXO update manifest is invalid JSON.");
  }

  const currentVersion = Number(manifest.version_code);
  if (!Number.isSafeInteger(currentVersion) || currentVersion < 0) {
    throw new Error("The current NEXO update manifest has an invalid version code.");
  }
  return currentVersion;
}

function expectedApkPath(versionCode: number, runId: number, abi: AbiName): string {
  return `releases/nexo-${versionCode}-${runId}-${abi}.apk`;
}

function publicApkUrl(path: string): string {
  return supabase.storage.from(BUCKET).getPublicUrl(path).data.publicUrl;
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (request.method !== "POST") {
    return reply({ error: "Method not allowed." }, 405);
  }

  try {
    const githubToken = request.headers.get("x-github-actions-token")?.trim() ?? "";
    if (!githubToken) {
      return reply({ error: "A GitHub Actions token is required." }, 401);
    }

    const body = await request.json();
    const action = String(body.action ?? "");
    const allowedActions = ["prepare", "publish", "prepare_codespaces", "publish_codespaces"];
    if (!allowedActions.includes(action)) {
      return reply({ error: "Unknown publisher action." }, 400);
    }

    const isCodespacesAction = action === "prepare_codespaces" || action === "publish_codespaces";
    const versionCode = Number(body.version_code);
    const variants = parseVariants(body.variants);
    const buildSha = String(body.build_sha ?? "");
    const runId = isCodespacesAction ? versionCode : Number(body.run_id);
    const run = isCodespacesAction
      ? null
      : await validateGitHubRun(githubToken, runId, versionCode);

    if (isCodespacesAction) {
      await validateCodespacesBuild(githubToken, buildSha, versionCode);
    }

    const latestVersion = await getLatestVersionCode();
    if (versionCode <= latestVersion) {
      return reply({ error: "A newer or equal NEXO build is already published." }, 409);
    }

    if (action === "prepare" || action === "prepare_codespaces") {
      const prepared = [];
      for (const variant of variants) {
        const apkPath = expectedApkPath(versionCode, runId, variant.abi);
        const { data, error } = await supabase.storage
          .from(BUCKET)
          .createSignedUploadUrl(apkPath, { upsert: true });
        if (error || !data?.signedUrl) {
          throw new Error(`Could not create a secure upload URL for ${variant.abi}.`);
        }
        prepared.push({
          abi: variant.abi,
          sha256: variant.sha256,
          size_bytes: variant.size_bytes,
          apk_upload_url: absoluteSignedUrl(data.signedUrl),
          apk_public_url: publicApkUrl(apkPath),
        });
      }
      return reply({ variants: prepared });
    }

    const manifest = body.manifest ?? {};
    const manifestVariants = manifest.apk_variants;
    const expectedVersionName = isCodespacesAction
      ? `${BASE_VERSION_NAME}+cs.${buildSha.slice(0, 8)}`
      : `${BASE_VERSION_NAME}+${run!.run_number}`;
    const expectedBuildNumber = isCodespacesAction ? 0 : run!.run_number;
    const expectedBuildSha = isCodespacesAction ? buildSha : run!.head_sha;

    if (!Array.isArray(manifestVariants) || manifestVariants.length !== variants.length) {
      return reply({ error: "Update manifest is missing device-specific APK variants." }, 400);
    }

    const primary = variants.find((variant) => variant.abi === "arm64-v8a")!;
    const primaryPath = expectedApkPath(versionCode, runId, primary.abi);
    const primaryUrl = publicApkUrl(primaryPath);

    if (
      manifest.package_name !== PACKAGE_NAME ||
      manifest.version_code !== versionCode ||
      manifest.version_name !== expectedVersionName ||
      manifest.build_number !== expectedBuildNumber ||
      manifest.build_sha !== expectedBuildSha ||
      manifest.apk_url !== primaryUrl ||
      manifest.apk_sha256 !== primary.sha256 ||
      manifest.apk_size_bytes !== primary.size_bytes
    ) {
      return reply({ error: "Update manifest metadata does not match the verified APK build." }, 400);
    }

    for (const variant of variants) {
      const published = manifestVariants.find((item: Record<string, unknown>) => item.abi === variant.abi);
      const expectedUrl = publicApkUrl(expectedApkPath(versionCode, runId, variant.abi));
      if (
        !published ||
        published.apk_url !== expectedUrl ||
        published.apk_sha256 !== variant.sha256 ||
        published.apk_size_bytes !== variant.size_bytes
      ) {
        return reply({ error: `Manifest metadata does not match the ${variant.abi} APK.` }, 400);
      }
    }

    const { data, error } = await supabase.storage
      .from(BUCKET)
      .createSignedUploadUrl("latest.json", { upsert: true });
    if (error || !data?.signedUrl) {
      throw new Error("Could not create a secure update-manifest URL.");
    }

    return reply({ manifest_upload_url: absoluteSignedUrl(data.signedUrl) });
  } catch (error) {
    const message = error instanceof Error ? error.message : "Update publication failed.";
    console.error("NEXO_APP_UPDATE_PUBLISHER_ERROR", message);
    return reply({ error: message }, 400);
  }
});
