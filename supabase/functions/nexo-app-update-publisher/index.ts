import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const BUCKET = "nexo-app-updates";
const RELEASE_PREFIX = "releases/";
const REPOSITORY = "djashiq94/NEXO-Android";
const WORKFLOW_ID = 430591660;
const PACKAGE_NAME = "com.nexo.community";
const BASE_VERSION_NAME = "0.2.3";
const MAX_APK_BYTES = 49_000_000;
const ALLOWED_ABIS = ["arm64-v8a", "armeabi-v7a", "x86_64", "x86"] as const;

type AbiName = typeof ALLOWED_ABIS[number];
type VariantInput = { abi: AbiName; sha256: string; size_bytes: number };
type BootstrapInput = { sha256: string; size_bytes: number };

const supabase = createClient(SUPABASE_URL, SERVICE_ROLE_KEY, {
  auth: { persistSession: false, autoRefreshToken: false },
});

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-github-actions-token",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
};

function reply(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store, no-transform" },
  });
}

function absoluteSignedUrl(value: string): string {
  if (value.startsWith("https://")) return value;
  if (value.startsWith("/storage/v1/")) return SUPABASE_URL + value;
  if (value.startsWith("/")) return SUPABASE_URL + "/storage/v1" + value;
  return new URL(value, SUPABASE_URL + "/storage/v1/").toString();
}

function publicUrl(path: string): string {
  return supabase.storage.from(BUCKET).getPublicUrl(path).data.publicUrl;
}

function parseVariants(value: unknown): VariantInput[] {
  if (!Array.isArray(value) || value.length !== ALLOWED_ABIS.length) {
    throw new Error("Exactly four ABI-specific APK variants are required.");
  }
  const variants = value.map((item) => {
    const abi = String(item?.abi ?? "");
    const sha256 = String(item?.sha256 ?? "").toLowerCase();
    const sizeBytes = Number(item?.size_bytes);
    if (!ALLOWED_ABIS.includes(abi as AbiName)) {
      throw new Error("The release contains an unsupported Android ABI.");
    }
    if (!/^[a-f0-9]{64}$/.test(sha256)) throw new Error("Invalid APK SHA-256 checksum.");
    if (!Number.isSafeInteger(sizeBytes) || sizeBytes <= 0 || sizeBytes > MAX_APK_BYTES) {
      throw new Error("An ABI APK exceeds the 49 MB publication limit.");
    }
    return { abi: abi as AbiName, sha256, size_bytes: sizeBytes };
  });
  if (new Set(variants.map((item) => item.abi)).size !== ALLOWED_ABIS.length ||
      ALLOWED_ABIS.some((abi) => !variants.some((item) => item.abi === abi))) {
    throw new Error("The release must contain each supported ABI exactly once.");
  }
  return variants;
}

async function githubHeaders(token: string) {
  return {
    Authorization: `Bearer ${token}`,
    Accept: "application/vnd.github+json",
    "X-GitHub-Api-Version": "2022-11-28",
    "User-Agent": "NEXO-App-Update-Publisher",
  };
}

async function validateGitHubRun(token: string, runId: number, versionCode: number) {
  if (!Number.isSafeInteger(runId) || runId <= 0) throw new Error("Invalid GitHub Actions run ID.");
  if (!Number.isSafeInteger(versionCode) || versionCode <= 0 || versionCode > 2_100_000_000) {
    throw new Error("Invalid Android application version code.");
  }

  const response = await fetch(
    `https://api.github.com/repos/${REPOSITORY}/actions/runs/${runId}`,
    { headers: await githubHeaders(token) },
  );
  if (!response.ok) throw new Error("GitHub could not verify this build.");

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

async function getLatestVersionCode(): Promise<number> {
  const { data, error } = await supabase
    .from("nexo_app_releases")
    .select("version_code")
    .eq("id", "current")
    .maybeSingle();

  if (error) throw new Error("Could not read current NEXO release.");
  const version = Number(data?.version_code ?? 0);
  if (!Number.isSafeInteger(version) || version < 0) throw new Error("Current release version is invalid.");
  return version;
}

function releasePath(versionCode: number, runId: number, abi: AbiName | "universal"): string {
  return `${RELEASE_PREFIX}nexo-${versionCode}-${runId}-${abi}.apk`;
}

async function cleanupOldApks(): Promise<number> {
  // Retain exactly four supported ABI files for each of the two newest
  // distinct release versions. Only recognized NEXO APK names are eligible.
  const allFiles: Array<{ name: string }> = [];
  let offset = 0;
  while (offset < 10000) {
    const { data, error } = await supabase.storage.from(BUCKET).list("releases", {
      limit: 1000,
      offset,
    });
    if (error || !data) {
      throw new Error("Could not inventory NEXO release APKs for safe retention.");
    }
    allFiles.push(...data.filter((item) => typeof item.name === "string"));
    if (data.length < 1000) break;
    offset += 1000;
  }
  if (offset >= 10000 && allFiles.length >= 10000) {
    throw new Error("NEXO release inventory exceeded the safe cleanup scan limit.");
  }

  const recognized = allFiles.flatMap((file) => {
    const match = /^nexo-(\d+)-(\d+)-(arm64-v8a|armeabi-v7a|x86_64|x86|universal)\.apk$/.exec(file.name);
    return match ? [{ name: file.name, version: Number(match[1]), abi: match[3] }] : [];
  });
  const retainedVersions = new Set(
    [...new Set(recognized.map((file) => file.version))]
      .sort((a, b) => b - a)
      .slice(0, 2),
  );
  const obsolete = recognized
    .filter((file) => !retainedVersions.has(file.version) || (file.abi === "universal" && file.version !== Math.max(...retainedVersions)))
    .map((file) => `${RELEASE_PREFIX}${file.name}`);

  let deleted = 0;
  for (let index = 0; index < obsolete.length; index += 100) {
    const batch = obsolete.slice(index, index + 100);
    const { error } = await supabase.storage.from(BUCKET).remove(batch);
    if (error) {
      throw new Error("NEXO APK retention cleanup failed; unprocessed objects were preserved.");
    }
    deleted += batch.length;
  }
  return deleted;
}

async function publishRelease(
  versionCode: number,
  versionName: string,
  buildSha: string,
  buildNumber: number,
  runId: number,
  variants: VariantInput[],
  bootstrap: BootstrapInput | null,
  bootstrapPublicUrl: string | null,
  releaseNotes: string,
) {
  const publishedAt = new Date().toISOString();
  const apkVariants = variants.map((variant) => {
    const apkPath = releasePath(versionCode, runId, variant.abi);
    return {
      abi: variant.abi,
      apk_url: publicUrl(apkPath),
      apk_sha256: variant.sha256,
      apk_size_bytes: variant.size_bytes,
    };
  });
  const primary = apkVariants.find((item) => item.abi === "arm64-v8a")!;
  const primaryUrl = bootstrapPublicUrl ?? primary.apk_url;
  const primarySha256 = bootstrap?.sha256 ?? primary.apk_sha256;
  const primarySizeBytes = bootstrap?.size_bytes ?? primary.apk_size_bytes;
  const manifest = {
    package_name: PACKAGE_NAME,
    version_code: versionCode,
    version_name: versionName,
    apk_url: primaryUrl,
    apk_sha256: primarySha256,
    apk_size_bytes: primarySizeBytes,
    release_notes: releaseNotes.slice(0, 300),
    build_number: buildNumber,
    build_sha: buildSha,
    published_at: publishedAt,
    apk_variants: apkVariants,
    storage_provider: "supabase",
  };

  if (bootstrap) {
    const bootstrapFilename = releasePath(versionCode, runId, "universal").split("/").pop()!;
    const { data: bootstrapInfo, error: bootstrapError } = await supabase.storage
      .from(BUCKET)
      .list("releases", { search: bootstrapFilename, limit: 10 });
    if (bootstrapError || !bootstrapInfo?.some((item) => item.name === bootstrapFilename)) {
      throw new Error("Universal bootstrap APK was not found in Supabase Storage.");
    }
  }

  for (const variant of variants) {
    const filename = releasePath(versionCode, runId, variant.abi).split("/").pop()!;
    const { data: objectInfo, error: objectError } = await supabase.storage
      .from(BUCKET)
      .list("releases", { search: filename, limit: 10 });
    if (objectError || !objectInfo?.some((item) => item.name === filename)) {
      throw new Error(`Uploaded ${variant.abi} APK was not found in Supabase Storage.`);
    }
  }

  const { error: upsertError } = await supabase
    .from("nexo_app_releases")
    .upsert({
      id: "current",
      manifest_json: manifest,
      version_code: versionCode,
      version_name: versionName,
      build_sha: buildSha,
      published_at: publishedAt,
      updated_at: publishedAt,
    }, { onConflict: "id" });
  if (upsertError) throw new Error("Could not publish NEXO release metadata.");

  // Never prune the previous release until the public manifest row can be
  // read back and its four ABI records match this completed upload.
  const { data: readback, error: readbackError } = await supabase
    .from("nexo_app_releases")
    .select("manifest_json")
    .eq("id", "current")
    .single();
  const confirmed = readback?.manifest_json as typeof manifest | undefined;
  if (
    readbackError ||
    !confirmed ||
    confirmed.version_code !== versionCode ||
    confirmed.build_sha !== buildSha ||
    !Array.isArray(confirmed.apk_variants) ||
    confirmed.apk_variants.length !== ALLOWED_ABIS.length ||
    ALLOWED_ABIS.some((abi) => !confirmed.apk_variants.some((item) => item.abi === abi))
  ) {
    throw new Error("Published NEXO manifest read-back failed; previous APK releases were retained.");
  }

  const deleted = await cleanupOldApks();
  return { manifest, deleted_previous_apks: deleted };
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });

  try {
    if (request.method === "GET") {
      const { data, error } = await supabase
        .from("nexo_app_releases")
        .select("manifest_json")
        .eq("id", "current")
        .maybeSingle();
      if (error) return reply({ error: "Could not read the current NEXO release." }, 500);
      if (!data) return reply({ error: "No NEXO app release is published yet." }, 404);
      return reply(data.manifest_json);
    }

    if (request.method !== "POST") return reply({ error: "Method not allowed." }, 405);

    const githubToken = request.headers.get("x-github-actions-token")?.trim() ?? "";
    if (!githubToken) return reply({ error: "A GitHub Actions token is required." }, 401);

    const body = await request.json();
    const action = String(body.action ?? "");
    if (!["prepare", "publish"].includes(action)) return reply({ error: "Unknown publisher action." }, 400);

    const versionCode = Number(body.version_code);
    const variants = parseVariants(body.variants);
    const bootstrapBody = body.bootstrap ?? null;
    const bootstrap: BootstrapInput | null = bootstrapBody
      ? { sha256: String(bootstrapBody.sha256 ?? "").toLowerCase(), size_bytes: Number(bootstrapBody.size_bytes) }
      : null;
    if (bootstrap) {
      if (!/^[a-f0-9]{64}$/.test(bootstrap.sha256) ||
          !Number.isSafeInteger(bootstrap.size_bytes) ||
          bootstrap.size_bytes <= 0 ||
          bootstrap.size_bytes > MAX_APK_BYTES) {
        throw new Error("Invalid universal bootstrap APK metadata.");
      }
    }
    const runId = Number(body.run_id);
    const run = await validateGitHubRun(githubToken, runId, versionCode);
    const latestVersion = await getLatestVersionCode();
    if (versionCode <= latestVersion) return reply({ error: "A newer or equal NEXO build is already published." }, 409);

    if (action === "prepare") {
      const uploads = [];
      for (const variant of variants) {
        const apkPath = releasePath(versionCode, runId, variant.abi);
        const { data, error } = await supabase.storage
          .from(BUCKET)
          .createSignedUploadUrl(apkPath, { upsert: true });
        if (error || !data?.signedUrl) {
          throw new Error(`Could not create the secure ${variant.abi} APK upload URL.`);
        }
        uploads.push({
          abi: variant.abi,
          apk_path: apkPath,
          apk_upload_url: absoluteSignedUrl(data.signedUrl),
          apk_public_url: publicUrl(apkPath),
        });
      }
      if (bootstrap) {
        const apkPath = releasePath(versionCode, runId, "universal");
        const { data, error } = await supabase.storage
          .from(BUCKET)
          .createSignedUploadUrl(apkPath, { upsert: true });
        if (error || !data?.signedUrl) {
          throw new Error("Could not create the secure universal bootstrap APK upload URL.");
        }
        uploads.push({
          abi: "universal",
          apk_path: apkPath,
          apk_upload_url: absoluteSignedUrl(data.signedUrl),
          apk_public_url: publicUrl(apkPath),
        });
      }
      return reply({
        version_code: versionCode,
        run_id: runId,
        uploads,
        expires_in_seconds: 7200,
      });
    }

    const manifest = body.manifest ?? {};
    const manifestVariants = Array.isArray(manifest.apk_variants) ? manifest.apk_variants : [];
    const expectedVersionName = `${BASE_VERSION_NAME}+${run.run_number}`;
    const primary = variants.find((item) => item.abi === "arm64-v8a")!;
    const primaryPath = releasePath(versionCode, runId, "arm64-v8a");
    const bootstrapPath = bootstrap ? releasePath(versionCode, runId, "universal") : null;
    const expectedPrimaryUrl = bootstrap ? publicUrl(bootstrapPath!) : publicUrl(primaryPath);
    const variantsMatch = manifestVariants.length === variants.length && variants.every((variant) => {
      const published = manifestVariants.find((item: any) => item?.abi === variant.abi);
      const expectedUrl = publicUrl(releasePath(versionCode, runId, variant.abi));
      return published &&
        published.apk_url === expectedUrl &&
        published.apk_sha256 === variant.sha256 &&
        published.apk_size_bytes === variant.size_bytes;
    });
    if (
      manifest.package_name !== PACKAGE_NAME ||
      manifest.version_code !== versionCode ||
      manifest.version_name !== expectedVersionName ||
      manifest.build_number !== run.run_number ||
      manifest.build_sha !== run.head_sha ||
      manifest.apk_url !== expectedPrimaryUrl ||
      manifest.apk_sha256 !== (bootstrap?.sha256 ?? primary.sha256) ||
      manifest.apk_size_bytes !== (bootstrap?.size_bytes ?? primary.size_bytes) ||
      !variantsMatch
    ) {
      return reply({ error: "Release metadata does not match the verified four-ABI GitHub build." }, 400);
    }

    const result = await publishRelease(
      versionCode,
      expectedVersionName,
      run.head_sha,
      run.run_number,
      runId,
      variants,
      bootstrap,
      bootstrap ? publicUrl(bootstrapPath!) : null,
      String(manifest.release_notes ?? ""),
    );
    return reply({ ...result, published: true });
  } catch (error) {
    const message = error instanceof Error ? error.message : "NEXO release publication failed.";
    console.error("NEXO_APP_UPDATE_PUBLISHER_ERROR", message);
    return reply({ error: message }, 400);
  }
});
