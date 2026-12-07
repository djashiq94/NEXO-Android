import { createClient, type SupabaseClient } from "jsr:@supabase/supabase-js@2";
import { Secret, TOTP } from "npm:otpauth@9.3.6";
import { isSafeNexoIntegrationTestTarget } from "./_shared/integration_test_safety.ts";

function assert(condition: unknown, message: string): asserts condition {
  if (!condition) throw new Error(message);
}

function jwtSessionId(accessToken: string): string {
  const payload = accessToken.split(".")[1];
  assert(payload, "Access token did not contain a JWT payload.");
  const normalized = payload.replace(/-/g, "+").replace(/_/g, "/");
  const decoded = JSON.parse(atob(normalized.padEnd(Math.ceil(normalized.length / 4) * 4, "=")));
  assert(typeof decoded.session_id === "string", "JWT did not contain a session_id claim.");
  return decoded.session_id;
}

type SecurityTestClient = SupabaseClient<any, "public", any, any, any>;
type SecurityTestChannel = ReturnType<SecurityTestClient["channel"]>;

async function subscribeToOwnPresence(
  client: SecurityTestClient,
  userId: string,
): Promise<{ channel: SecurityTestChannel; status: string }> {
  const channel = client.channel(`nexo:presence:${userId}`, {
    config: { private: true },
  });
  const status = await new Promise<string>((resolve) => {
    const timeout = setTimeout(() => resolve("TIMEOUT"), 10_000);
    channel.subscribe((nextStatus) => {
      if (nextStatus === "SUBSCRIBED" || nextStatus === "CHANNEL_ERROR" || nextStatus === "TIMED_OUT") {
        clearTimeout(timeout);
        resolve(nextStatus);
      }
    });
  });
  return { channel, status };
}

function totpCode(secret: string, email: string): string {
  const totp = new TOTP({
    issuer: "NEXO",
    label: email,
    algorithm: "SHA1",
    digits: 6,
    period: 30,
    secret: Secret.fromBase32(secret),
  });
  return totp.generate();
}

// Never fall back to generic Supabase environment variables: this suite
// enrolls/removes a TOTP factor and revokes a session on its test account.
const url = Deno.env.get("NEXO_SECURITY_TEST_SUPABASE_URL");
const key = Deno.env.get("NEXO_SECURITY_TEST_PUBLISHABLE_KEY");
const email = Deno.env.get("NEXO_SECURITY_TEST_EMAIL");
const password = Deno.env.get("NEXO_SECURITY_TEST_PASSWORD");
const expectedUserId = Deno.env.get("NEXO_SECURITY_TEST_USER_ID");
const safeTarget = isSafeNexoIntegrationTestTarget({
  url,
  projectRef: Deno.env.get("NEXO_TEST_SUPABASE_PROJECT_REF"),
  allowMutations: Deno.env.get("NEXO_TEST_ALLOW_MUTATIONS"),
});
const enabled = Boolean(url && key && email && password && expectedUserId && safeTarget);
if ((url || key || email || password) && !enabled) {
  console.warn(
    "Live security integration test ignored: configure a dedicated non-production project, matching project ref, dedicated test account and NEXO_TEST_ALLOW_MUTATIONS=true.",
  );
}

Deno.test({
  name: "live Supabase MFA, storage, calling and per-session revocation integration",
  ignore: !enabled,
  fn: async () => {
    const primary = createClient(url!, key!, {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const challengeClient = createClient(url!, key!, {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    let factorId: string | null = null;

    try {
      const primaryLogin = await primary.auth.signInWithPassword({ email: email!, password: password! });
      assert(!primaryLogin.error && primaryLogin.data.session, "Primary integration-test login failed.");
      assert(
        primaryLogin.data.user.id === expectedUserId,
        "Security integration credentials did not match the explicitly allowed test-user ID.",
      );
      const enrollment = await primary.auth.mfa.enroll({
        factorType: "totp",
        friendlyName: "NEXO automated security integration",
      });
      assert(!enrollment.error, enrollment.error?.message ?? "TOTP enrollment failed.");
      factorId = enrollment.data.id;
      const secret = enrollment.data.totp.secret;

      const primaryChallenge = await primary.auth.mfa.challenge({ factorId });
      assert(!primaryChallenge.error, primaryChallenge.error?.message ?? "Primary TOTP challenge failed.");
      const primaryVerify = await primary.auth.mfa.verify({
        factorId,
        challengeId: primaryChallenge.data.id,
        code: totpCode(secret, email!),
      });
      assert(!primaryVerify.error, primaryVerify.error?.message ?? "Primary TOTP verification failed.");
      const primaryAssurance = await primary.auth.mfa.getAuthenticatorAssuranceLevel();
      assert(primaryAssurance.data?.currentLevel === "aal2", "Verified primary session did not reach AAL2.");

      const secondLogin = await challengeClient.auth.signInWithPassword({ email: email!, password: password! });
      assert(!secondLogin.error && secondLogin.data.session, "Second integration-test login failed.");
      assert(
        secondLogin.data.user.id === expectedUserId,
        "Second security integration login did not match the explicitly allowed test-user ID.",
      );
      const secondSessionId = jwtSessionId(secondLogin.data.session.access_token);
      await challengeClient.realtime.setAuth(secondLogin.data.session.access_token);
      const secondAssurance = await challengeClient.auth.mfa.getAuthenticatorAssuranceLevel();
      assert(
        secondAssurance.data?.currentLevel === "aal1" && secondAssurance.data?.nextLevel === "aal2",
        "Second login did not start at AAL1 with AAL2 required.",
      );

      const aal1Presence = await subscribeToOwnPresence(
        challengeClient,
        secondLogin.data.user.id,
      );
      assert(
        aal1Presence.status === "CHANNEL_ERROR",
        "Realtime presence did not reject the AAL1 session.",
      );
      await challengeClient.removeChannel(aal1Presence.channel);

      const blockedRest = await challengeClient.from("profiles").select("id").limit(1);
      assert(
        Boolean(blockedRest.error) && String(blockedRest.error?.details ?? "").includes("NEXO_MFA_REQUIRED"),
        "PostgREST did not reject the AAL1 session for an MFA-enrolled account.",
      );

      const blockedStorage = await challengeClient.storage.from("nexo-profile-media").list();
      assert(Boolean(blockedStorage.error), "Storage did not reject the AAL1 session.");

      const callUrl = `${url}/functions/v1/nexo-call-session`;
      const callResponse = await fetch(callUrl, {
        method: "POST",
        headers: {
          apikey: key!,
          Authorization: `Bearer ${secondLogin.data.session.access_token}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ action: "invalid_test_action" }),
      });
      const callBody = await callResponse.json().catch(() => ({}));
      assert(
        callResponse.status === 403 && callBody.code === "MFA_REQUIRED",
        "Calling Edge Function did not reject the AAL1 session before privileged work.",
      );

      const secondChallenge = await challengeClient.auth.mfa.challenge({ factorId });
      assert(!secondChallenge.error, secondChallenge.error?.message ?? "Second TOTP challenge failed.");
      const secondVerify = await challengeClient.auth.mfa.verify({
        factorId,
        challengeId: secondChallenge.data.id,
        code: totpCode(secret, email!),
      });
      assert(!secondVerify.error, secondVerify.error?.message ?? "Second TOTP verification failed.");
      const secondAal2 = await challengeClient.auth.mfa.getAuthenticatorAssuranceLevel();
      assert(secondAal2.data?.currentLevel === "aal2", "Second session did not reach AAL2.");

      const secondAal2Session = await challengeClient.auth.getSession();
      assert(secondAal2Session.data.session, "Verified AAL2 session token is unavailable.");
      await challengeClient.realtime.setAuth(secondAal2Session.data.session.access_token);
      const aal2Call = await fetch(callUrl, {
        method: "POST",
        headers: {
          apikey: key!,
          Authorization: `Bearer ${secondAal2Session.data.session.access_token}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ action: "invalid_test_action" }),
      });
      assert(
        aal2Call.status !== 403,
        "Calling Edge Function rejected a verified AAL2 session.",
      );

      const aal2Presence = await subscribeToOwnPresence(
        challengeClient,
        secondLogin.data.user.id,
      );
      assert(aal2Presence.status === "SUBSCRIBED", "Realtime presence did not accept the AAL2 session.");
      const presenceTrack = await aal2Presence.channel.track({ status: "online" });
      assert(presenceTrack === "ok", "AAL2 session could not publish authorized presence.");
      await challengeClient.removeChannel(aal2Presence.channel);

      const listedSessions = await primary.rpc("nexo_auth_sessions_get_my", {
        p_limit: 100,
        p_offset: 0,
      });
      assert(!listedSessions.error, listedSessions.error?.message ?? "Could not list active sessions.");
      const target = (listedSessions.data as Array<{ session_id: string }>).find(
        (session) => session.session_id === secondSessionId,
      );
      assert(target, "The second login session was not present in the session inventory.");

      const revoked = await primary.rpc("nexo_auth_sessions_revoke", {
        p_session_id: secondSessionId,
      });
      assert(!revoked.error && revoked.data === true, "Individual session revocation failed.");
      await challengeClient.realtime.setAuth(secondAal2Session.data.session.access_token);

      const revokedPresence = await subscribeToOwnPresence(
        challengeClient,
        secondLogin.data.user.id,
      );
      assert(
        revokedPresence.status === "CHANNEL_ERROR",
        "Realtime presence accepted a revoked session.",
      );
      await challengeClient.removeChannel(revokedPresence.channel);

      const revokedStorage = await challengeClient.storage.from("nexo-profile-media").list();
      assert(Boolean(revokedStorage.error), "Storage accepted a revoked session.");

      const revokedRest = await challengeClient.from("profiles").select("id").limit(1);
      assert(
        Boolean(revokedRest.error) && String(revokedRest.error?.details ?? "").includes("NEXO_SESSION_REVOKED"),
        "The revoked session's still-unexpired access token was not rejected by PostgREST.",
      );

      const primaryStillWorks = await primary.from("profiles").select("id").limit(1);
      assert(!primaryStillWorks.error, "Revoking another session unexpectedly affected the current session.");

      const revokedCall = await fetch(callUrl, {
        method: "POST",
        headers: {
          apikey: key!,
          Authorization: `Bearer ${secondLogin.data.session.access_token}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ action: "invalid_test_action" }),
      });
      assert(revokedCall.status === 401, "Calling Edge Function accepted a revoked session.");
    } finally {
      if (factorId) {
        await primary.auth.mfa.unenroll({ factorId }).catch(() => undefined);
      }
      await Promise.all([
        primary.auth.signOut().catch(() => undefined),
        challengeClient.auth.signOut().catch(() => undefined),
      ]);
    }
  },
});
