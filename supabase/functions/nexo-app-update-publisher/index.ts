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
const APK_SUFFIX = "universal";

type ApkInput = { sha256: string; size_bytes: number };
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

function parseApk(value: unknown): ApkInput {
  const sha256 = String((value as any)?.sha256 ?? "").toLowerCase();
  const sizeBytes = Number((value as any)?.size_bytes);
  if (!/^[a-f0-9]{64}$/.test(sha256)) throw new Error("Invalid universal APK SHA-256 checksum.");
  if (!Number.isSafeInteger(sizeBytes) || sizeBytes <= 0 || sizeBytes > MAX_APK_BYTES) {
    throw new Error("Universal APK exceeds the 49 MB publication limit.");
  }
  return { sha256, size_bytes: sizeBytes };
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
  ) throw new Error("This is not an active NEXO main-branch release build.");
  return run;
}

async function getLatestVersionCode(): Promise<number> {
  const { data, error } = await supabase.from("nexo_app_releases")
    .select("version_code").eq("id", "current").maybeSingle();
  if (error) throw new Error("Could not read current NEXO release.");
  const version = Number(data?.version_code ?? 0);
  if (!Number.isSafeInteger(version) || version < 0) throw new Error("Current release version is invalid.");
  return version;
}

function releasePath(versionCode: number, runId: number): string {
  return `${RELEASE_PREFIX}nexo-${versionCode}-${runId}-${APK_SUFFIX}.apk`;
}

async function cleanupOldReleases(): Promise<number> {
  const allFiles: Array<{ name: string }> = [];
  let offset = 0;
  while (offset < 10000) {
    const { data, error } = await supabase.storage.from(BUCKET).list("releases", { limit: 1000, offset });
    if (error || !data) throw new Error("Could not inventory NEXO APK releases for safe retention.");
    allFiles.push(...data.filter((item) => typeof item.name === "string"));
    if (data.length < 1000) break;
    offset += 1000;
  }
  if (offset >= 10000 && allFiles.length >= 10000) {
    throw new Error("NEXO release inventory exceeded the safe cleanup scan limit.");
  }

  // Recognize both current universal APKs and legacy ABI APKs. Retain every
  // artifact belonging to the four newest distinct version codes.
  const recognized = allFiles.flatMap((file) => {
    const match = /^nexo-(\\d+)-(\\d+)-(arm64-v8a|armeabi-v7a|x86_64|x86|universal)\\.apk$/.exec(file.name);
    return match ? [{ name: file.name, version: Number(match[1]) }] : [];
  });
  const retainedVersions = new Set(
    [...new Set(recognized.map((file) => file.version))].sort((a, b) => b - a).slice(0, 4),
  );
  const obsolete = recognized.filter((file) => !retainedVersions.has(file.version))
    .map((file) => `${RELEASE_PREFIX}${file.name}`);
  let deleted = 0;
  for (let index = 0; index < obsolete.length; index += 100) {
    const { error } = await supabase.storage.from(BUCKET).remove(obsolete.slice(index, index + 100));
    if (error) throw new Error("NEXO APK retention cleanup failed; unprocessed objects were preserved.");
    deleted += Math.min(100, obsolete.length - index);
  }
  return deleted;
}

async function publishRelease(
  versionCode: number,
  versionName: string,
  buildSha: string,
  buildNumber: number,
  runId: number,
  apk: ApkInput,
  releaseNotes: string,
) {
  const publishedAt = new Date().toISOString();
  const apkPath = releasePath(versionCode, runId);
  const manifest = {
    package_name: PACKAGE_NAME,
    version_code: versionCode,
    version_name: versionName,
    apk_url: publicUrl(apkPath),
    apk_sha256: apk.sha256,
    apk_size_bytes: apk.size_bytes,
    release_notes: releaseNotes.slice(0, 300),
    build_number: buildNumber,
    build_sha: buildSha,
    published_at: publishedAt,
    storage_provider: "supabase",
  };

  const { data: objects, error: objectError } = await supabase.storage.from(BUCKET)
    .list("releases", { search: apkPath.split("/").pop()!, limit: 10 });
  if (objectError || !objects?.some((item) => item.name === apkPath.split("/").pop())) {
    throw new Error("Uploaded universal APK was not found in Supabase Storage.");
  }

  const { error: upsertError } = await supabase.from("nexo_app_releases").upsert({
    id: "current",
    manifest_json: manifest,
    version_code: versionCode,
    version_name: versionName,
    build_sha: buildSha,
    published_at: publishedAt,
    updated_at: publishedAt,
  }, { onConflict: "id" });
  if (upsertError) throw new Error("Could not publish NEXO release metadata.");

  const { data: readback, error: readbackError } = await supabase.from("nexo_app_releases")
    .select("manifest_json").eq("id", "current").single();
  const confirmed = readback?.manifest_json as typeof manifest | undefined;
  if (
    readbackError || !confirmed ||
    confirmed.version_code !== versionCode ||
    confirmed.build_sha !== buildSha ||
    confirmed.apk_url !== manifest.apk_url ||
    confirmed.apk_sha256 !== apk.sha256 ||
    confirmed.apk_size_bytes !== apk.size_bytes ||
    "apk_variants" in confirmed
  ) throw new Error("Published universal APK manifest read-back failed; previous releases were retained.");

  const deleted = await cleanupOldReleases();
  return { manifest, deleted_obsolete_apks: deleted, retained_release_count: 4 };
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  try {
    if (request.method === "GET") {
      const { data, error } = await supabase.from("nexo_app_releases")
        .select("manifest_json").eq("id", "current").maybeSingle();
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
    const apk = parseApk(body.apk);
    const runId = Number(body.run_id);
    const run = await validateGitHubRun(githubToken, runId, versionCode);
    const latestVersion = await getLatestVersionCode();
    if (versionCode <= latestVersion) return reply({ error: "A newer or equal NEXO build is already published." }, 409);

    if (action === "prepare") {
      const apkPath = releasePath(versionCode, runId);
      const { data, error } = await supabase.storage.from(BUCKET)
        .createSignedUploadUrl(apkPath, { upsert: true });
      if (error || !data?.signedUrl) throw new Error("Could not create the secure universal APK upload URL.");
      return reply({
        version_code: versionCode,
        run_id: runId,
        upload: {
          apk_path: apkPath,
          apk_upload_url: absoluteSignedUrl(data.signedUrl),
          apk_public_url: publicUrl(apkPath),
        },
        expires_in_seconds: 7200,
      });
    }

    const manifest = body.manifest ?? {};
    const expectedVersionName = `${BASE_VERSION_NAME}+${run.run_number}`;
    const expectedUrl = publicUrl(releasePath(versionCode, runId));
    if (
      manifest.package_name !== PACKAGE_NAME ||
      manifest.version_code !== versionCode ||
      manifest.version_name !== expectedVersionName ||
      manifest.build_number !== run.run_number ||
      manifest.build_sha !== run.head_sha ||
      manifest.apk_url !== expectedUrl ||
      manifest.apk_sha256 !== apk.sha256 ||
      manifest.apk_size_bytes !== apk.size_bytes ||
      "apk_variants" in manifest
    ) return reply({ error: "Release metadata does not match the verified universal APK build." }, 400);

    const result = await publishRelease(
      versionCode, expectedVersionName, run.head_sha, run.run_number, runId, apk,
      String(manifest.release_notes ?? ""),
    );
    return reply({ ...result, published: true });
  } catch (error) {
    const message = error instanceof Error ? error.message : "NEXO release publication failed.";
    console.error("NEXO_APP_UPDATE_PUBLISHER_ERROR", message);
    return reply({ error: message }, 400);
  }
});
