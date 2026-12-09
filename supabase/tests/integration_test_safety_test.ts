import {
  isSafeNexoIntegrationTestTarget,
  NEXO_CONNECTED_LIVE_PROJECT_REF,
} from "./_shared/integration_test_safety.ts";

function assert(condition: unknown, message: string): asserts condition {
  if (!condition) throw new Error(message);
}

const nonProductionRef = "abcdefghijklmnopqrst";
const safeTarget = {
  url: `https://${nonProductionRef}.supabase.co`,
  projectRef: nonProductionRef,
  allowMutations: "true",
};

Deno.test("dedicated non-production project is accepted only with explicit mutation approval", () => {
  assert(isSafeNexoIntegrationTestTarget(safeTarget), "Expected a correctly declared non-production target to be accepted.");
});

Deno.test("live integration tests are disabled without explicit mutation approval", () => {
  assert(!isSafeNexoIntegrationTestTarget({ ...safeTarget, allowMutations: null }), "A target without explicit approval was accepted.");
  assert(!isSafeNexoIntegrationTestTarget({ ...safeTarget, allowMutations: "false" }), "A false approval value was accepted.");
});

Deno.test("the connected live project is always rejected", () => {
  assert(
    !isSafeNexoIntegrationTestTarget({
      url: `https://${NEXO_CONNECTED_LIVE_PROJECT_REF}.supabase.co`,
      projectRef: NEXO_CONNECTED_LIVE_PROJECT_REF,
      allowMutations: "true",
    }),
    "The connected live Supabase project was accepted for destructive integration tests.",
  );
});

Deno.test("project-ref and URL-host mismatch is rejected", () => {
  assert(
    !isSafeNexoIntegrationTestTarget({
      ...safeTarget,
      url: `https://${NEXO_CONNECTED_LIVE_PROJECT_REF}.supabase.co`,
    }),
    "A mismatched URL and project ref were accepted.",
  );
});

Deno.test("custom domains, insecure URLs and URL paths are rejected", () => {
  assert(!isSafeNexoIntegrationTestTarget({ ...safeTarget, url: "https://db.example.com" }), "A custom domain was accepted.");
  assert(!isSafeNexoIntegrationTestTarget({ ...safeTarget, url: `http://${nonProductionRef}.supabase.co` }), "An HTTP URL was accepted.");
  assert(!isSafeNexoIntegrationTestTarget({ ...safeTarget, url: `https://${nonProductionRef}.supabase.co/rest/v1` }), "A URL with a path was accepted.");
});

Deno.test("non-standard ports are rejected even when the project host matches", () => {
  assert(
    !isSafeNexoIntegrationTestTarget({
      ...safeTarget,
      url: `https://${nonProductionRef}.supabase.co:8443`,
    }),
    "A Supabase project URL with a non-standard port was accepted.",
  );
});

Deno.test("malformed project refs and credential-bearing URLs are rejected", () => {
  assert(!isSafeNexoIntegrationTestTarget({ ...safeTarget, projectRef: "production" }), "A malformed project ref was accepted.");
  assert(
    !isSafeNexoIntegrationTestTarget({
      ...safeTarget,
      url: `https://user:pass@${nonProductionRef}.supabase.co`,
    }),
    "A URL containing credentials was accepted.",
  );
});
