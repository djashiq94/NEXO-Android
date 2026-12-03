import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const BUCKET = "nexo-app-updates";
const REPOSITORY = "djashiq94/NEXO-Android";
const WORKFLOW_ID = 430591660;
const PACKAGE_NAME = "com.nexo.community";
const BASE_VERSION_NAME = "0.2.3";
const MAX_APK_BYTES = 100 * 1024 * 1024;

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

async function validateGitHubRun(
  token: string,
  runId: number,
  versionCode: number,
  sha256: string,
  sizeBytes: number,
) {
  if (!Number.isSafeInteger(runId) || runId <= 0) {
    throw new Error("Invalid GitHub Actions run ID.");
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
    run.run_number !== versionCode ||
    !/^[a-f0-9]{40}$/i.test(run.head_sha)
  ) {
    throw new Error("This is not an active NEXO main-branch release build.");
  }

  if (!/^[a-f0-9]{64}$/i.test(sha256)) {
    throw new Error("Invalid APK SHA-256 checksum.");
  }
  if (!Number.isSafeInteger(sizeBytes) || sizeBytes <= 0 || sizeBytes > MAX_APK_BYTES) {
    throw new Error("APK size is outside the permitted limit.");
  }

  return run;
}

async function getLatestVersionCode(): Promise<number> {
  // Use authenticated Storage listing to distinguish an empty bucket from
  // a Storage/CDN outage. The initial release has no latest.json yet.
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

function expectedApkPath(versionCode: number, runId: number): string {
  return `releases/nexo-${versionCode}-${runId}.apk`;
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
    const action = body.action;
    const runId = Number(body.run_id);
    const versionCode = Number(body.version_code);
    const sha256 = String(body.sha256 ?? "").toLowerCase();
    const sizeBytes = Number(body.size_bytes);

    const run = await validateGitHubRun(
      githubToken,
      runId,
      versionCode,
      sha256,
      sizeBytes,
    );

    const latestVersion = await getLatestVersionCode();
    if (versionCode <= latestVersion) {
      return reply({ error: "A newer or equal NEXO build is already published." }, 409);
    }

    const apkPath = expectedApkPath(versionCode, runId);
    const expectedApkUrl = publicApkUrl(apkPath);

    if (action === "prepare") {
      const { data, error } = await supabase.storage
        .from(BUCKET)
        .createSignedUploadUrl(apkPath, { upsert: true });
      if (error || !data?.signedUrl) {
        throw new Error("Could not create a secure APK upload URL.");
      }

      return reply({
        apk_upload_url: absoluteSignedUrl(data.signedUrl),
        apk_public_url: expectedApkUrl,
      });
    }

    if (action === "publish") {
      const manifest = body.manifest ?? {};
      const expectedVersionName = `${BASE_VERSION_NAME}+${run.run_number}`;

      if (
        manifest.package_name !== PACKAGE_NAME ||
        manifest.version_code !== versionCode ||
        manifest.version_name !== expectedVersionName ||
        manifest.build_number !== run.run_number ||
        manifest.build_sha !== run.head_sha ||
        manifest.apk_url !== expectedApkUrl ||
        manifest.apk_sha256 !== sha256 ||
        manifest.apk_size_bytes !== sizeBytes
      ) {
        return reply({ error: "Update manifest does not match the verified APK build." }, 400);
      }

      const { data, error } = await supabase.storage
        .from(BUCKET)
        .createSignedUploadUrl("latest.json", { upsert: true });
      if (error || !data?.signedUrl) {
        throw new Error("Could not create a secure update-manifest URL.");
      }

      return reply({ manifest_upload_url: absoluteSignedUrl(data.signedUrl) });
    }

    return reply({ error: "Unknown publisher action." }, 400);
  } catch (error) {
    const message = error instanceof Error ? error.message : "Update publication failed.";
    console.error("NEXO_APP_UPDATE_PUBLISHER_ERROR", message);
    return reply({ error: message }, 400);
  }
});
