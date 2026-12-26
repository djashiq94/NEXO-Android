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
const ALLOWED_ABIS = ["universal"] as const;

type AbiName = typeof ALLOWED_ABIS[number];
type VariantInput = { abi: AbiName; sha256: string; size_bytes: number };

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
    headers: { ...corsHeaders, "Content-Type": "application/json; charset=utf-8" },
  });
}

function absoluteSignedUrl(value: string): string {\n  if (value.startsWith("https://")) return value;\n  if (value.startsWith("/storage/v1/")) return SUPABASE_URL + value;\n  if (value.startsWith("/")) return SUPABASE_URL + "/storage/v1" + value;\n  return new URL(value, SUPABASE_URL + "/storage/v1/").toString();\n}\n\nfunction publicUrl(path: string): string {
  return supabase.storage.from(BUCKET).getPublicUrl(path).data.publicUrl;
}

function parseVariants(value: unknown): VariantInput[] {
  if (!Array.isArray(value) || value.length !== 1) {
    throw new Error("Exactly one universal APK variant is required.");
  }
  const item = value[0];
  const abi = String(item?.abi ?? "");
  const sha256 = String(item?.sha256 ?? "").toLowerCase();
  const sizeBytes = Number(item?.size_bytes);

  if (abi !== "universal") throw new Error("The release must use the universal APK.");
  if (!/^[a-f0-9]{64}$/.test(sha256)) throw new Error("Invalid APK SHA-256 checksum.");
  if (!Number.isSafeInteger(sizeBytes) || sizeBytes <= 0 || sizeBytes > MAX_APK_BYTES) {
    throw new Error("APK exceeds the 49 MB publication limit.");
  }
  return [{ abi: "universal", sha256, size_bytes: sizeBytes }];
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

  if (error) throw new Error(`Could not read current NEXO release: ${error.message}`);
  const version = Number(data?.version_code ?? 0);
  if (!Number.isSafeInteger(version) || version < 0) throw new Error("Current release version is invalid.");
  return version;
}

function releasePath(versionCode: number, runId: number): string {
  return `${RELEASE_PREFIX}nexo-${versionCode}-${runId}-universal.apk`;
}

async function cleanupOldApks(keepPath: string) {
  const oldPaths: string[] = [];
  let offset = 0;

  while (true) {
    const { data, error } = await supabase.storage
      .from(BUCKET)
      .list(RELEASE_PREFIX.slice(0, -1), { limit: 1000, offset, sortBy: { column: "name", order: "asc" } });
    if (error) throw new Error(`Could not list old NEXO APKs: ${error.message}`);
    if (!data?.length) break;

    for (const item of data) {
      const path = `${RELEASE_PREFIX}${item.name}`;
      if (path !== keepPath && item.name.endsWith(".apk")) oldPaths.push(path);
    }
    if (data.length < 1000) break;
    offset += data.length;
  }

  for (let i = 0; i < oldPaths.length; i += 1000) {
    const batch = oldPaths.slice(i, i + 1000);
    const { error } = await supabase.storage.from(BUCKET).remove(batch);
    if (error) throw new Error(`Could not remove previous NEXO APKs: ${error.message}`);
  }
  return oldPaths.length;
}

async function publishRelease(
  versionCode: number,
  versionName: string,
  buildSha: string,
  buildNumber: number,
  runId: number,
  variant: VariantInput,
  releaseNotes: string,
) {
  const apkPath = releasePath(versionCode, runId);
  const apkUrl = publicUrl(apkPath);
  const publishedAt = new Date().toISOString();

  const manifest = {
    package_name: PACKAGE_NAME,
    version_code: versionCode,
    version_name: versionName,
    apk_url: apkUrl,
    apk_sha256: variant.sha256,
    apk_size_bytes: variant.size_bytes,
    release_notes: releaseNotes.slice(0, 300),
    build_number: buildNumber,
    build_sha: buildSha,
    published_at: publishedAt,
    apk_variants: [{
      abi: "universal",
      apk_url: apkUrl,
      apk_sha256: variant.sha256,
      apk_size_bytes: variant.size_bytes,
    }],
    storage_provider: "supabase",
  };

  const { data: objectInfo, error: objectError } = await supabase.storage
    .from(BUCKET)
    .list(RELEASE_PREFIX.slice(0, -1), { search: apkPath.split("/").pop()!, limit: 10 });
  if (objectError || !objectInfo?.some((item) => item.name === apkPath.split("/").pop())) {
    throw new Error("The uploaded APK was not found in Supabase Storage.");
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
  if (upsertError) throw new Error(`Could not publish NEXO release metadata: ${upsertError.message}`);

  const deleted = await cleanupOldApks(apkPath);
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
      if (error) return reply({ error: error.message }, 500);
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
    const runId = Number(body.run_id);
    const run = await validateGitHubRun(githubToken, runId, versionCode);
    const latestVersion = await getLatestVersionCode();
    if (versionCode <= latestVersion) return reply({ error: "A newer or equal NEXO build is already published." }, 409);

    const apkPath = releasePath(versionCode, runId);

    if (action === "prepare") {
      const { data, error } = await supabase.storage
        .from(BUCKET)
        .createSignedUploadUrl(apkPath, { upsert: true });
      if (error || !data?.signedUrl) throw new Error("Could not create the secure APK upload URL.");
      return reply({
        version_code: versionCode,
        run_id: runId,
        apk_path: apkPath,
        apk_upload_url: `${SUPABASE_URL}${data.signedUrl}`,
        apk_public_url: publicUrl(apkPath),
        expires_in_seconds: 7200,
      });
    }

    const manifest = body.manifest ?? {};
    const variant = variants[0];
    const expectedVersionName = `${BASE_VERSION_NAME}+${run.run_number}`;
    if (
      manifest.package_name !== PACKAGE_NAME ||
      manifest.version_code !== versionCode ||
      manifest.version_name !== expectedVersionName ||
      manifest.build_number !== run.run_number ||
      manifest.build_sha !== run.head_sha ||
      manifest.apk_url !== publicUrl(apkPath) ||
      manifest.apk_sha256 !== variant.sha256 ||
      manifest.apk_size_bytes !== variant.size_bytes
    ) {
      return reply({ error: "Release metadata does not match the verified GitHub build." }, 400);
    }

    const result = await publishRelease(
      versionCode,
      expectedVersionName,
      run.head_sha,
      run.run_number,
      runId,
      variant,
      String(manifest.release_notes ?? ""),
    );
    return reply({ ...result, published: true });
  } catch (error) {
    const message = error instanceof Error ? error.message : "NEXO release publication failed.";
    console.error("NEXO_APP_UPDATE_PUBLISHER_ERROR", message);
    return reply({ error: message }, 400);
  }
});
