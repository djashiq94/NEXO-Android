export const NEXO_CONNECTED_LIVE_PROJECT_REF = "jkulhszqwgfuyqnqhnes";

export type NexoIntegrationTestTarget = {
  url: string | null | undefined;
  projectRef: string | null | undefined;
  allowMutations: string | null | undefined;
};

/**
 * Permit destructive live integration tests only against an explicitly
 * acknowledged, dedicated non-production Supabase project.
 *
 * Requiring the URL host to match the declared project ref prevents a stale
 * or mismatched project-ref secret from silently authorizing another target.
 */
export function isSafeNexoIntegrationTestTarget(
  target: NexoIntegrationTestTarget,
): boolean {
  const urlValue = target.url?.trim() ?? "";
  const projectRef = target.projectRef?.trim() ?? "";

  if (target.allowMutations !== "true") return false;
  if (!/^[a-z0-9]{20}$/.test(projectRef)) return false;
  if (projectRef === NEXO_CONNECTED_LIVE_PROJECT_REF) return false;
  if (!urlValue) return false;

  try {
    const url = new URL(urlValue);
    if (url.protocol !== "https:") return false;
    // Supabase project URLs use the standard HTTPS origin; reject custom ports.
    if (url.port) return false;
    if (url.username || url.password) return false;
    if (url.search || url.hash) return false;
    if (url.pathname !== "/" && url.pathname !== "") return false;
    return url.hostname.toLowerCase() === `${projectRef}.supabase.co`;
  } catch {
    return false;
  }
}
