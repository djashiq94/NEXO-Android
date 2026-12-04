import {
  getActiveSessionFailure,
  getMfaGateFailure,
} from "./security.ts";

Deno.test("accounts without enrolled MFA are not forced through a challenge", () => {
  if (getMfaGateFailure(null, "aal1", "aal1") !== null) {
    throw new Error("AAL1 account without a required second factor was blocked.");
  }
});

Deno.test("AAL1 session with an enrolled factor is blocked until AAL2", () => {
  const failure = getMfaGateFailure(null, "aal2", "aal1");
  if (failure?.code !== "MFA_REQUIRED" || failure.status !== 403) {
    throw new Error("The AAL2 challenge was not enforced.");
  }
});

Deno.test("AAL2 session passes the MFA gate", () => {
  if (getMfaGateFailure(null, "aal2", "aal2") !== null) {
    throw new Error("A verified AAL2 session was incorrectly blocked.");
  }
});

Deno.test("unknown assurance level fails closed", () => {
  const failure = getMfaGateFailure(new Error("Auth unavailable"), null, null);
  if (failure?.code !== "MFA_CHECK_FAILED" || failure.status !== 403) {
    throw new Error("An assurance lookup failure did not fail closed.");
  }
});

Deno.test("revoked or expired session is rejected before privileged call work", () => {
  const failure = getActiveSessionFailure(new Error("Session missing"));
  if (failure?.code !== "SESSION_REVOKED" || failure.status !== 401) {
    throw new Error("A missing active-session row was not rejected.");
  }
});

Deno.test("valid active session passes the session gate", () => {
  if (getActiveSessionFailure(null) !== null) {
    throw new Error("A valid active session was incorrectly blocked.");
  }
});
