export type SecurityGateFailure = {
  status: 401 | 403;
  code: "MFA_CHECK_FAILED" | "MFA_REQUIRED" | "SESSION_REVOKED";
  message: string;
};

/** Fail closed when the Auth assurance-level lookup cannot be trusted. */
export function getMfaGateFailure(
  assuranceError: unknown,
  nextLevel: string | null | undefined,
  currentLevel: string | null | undefined,
): SecurityGateFailure | null {
  if (assuranceError) {
    return {
      status: 403,
      code: "MFA_CHECK_FAILED",
      message: "We could not verify your account security level. Try again.",
    };
  }

  if (nextLevel === "aal2" && currentLevel !== "aal2") {
    return {
      status: 403,
      code: "MFA_REQUIRED",
      message: "Complete two-factor verification before starting or managing a call.",
    };
  }

  return null;
}

/** A revoked/expired Supabase session must never reach service-role call code. */
export function getActiveSessionFailure(error: unknown): SecurityGateFailure | null {
  if (!error) return null;
  return {
    status: 401,
    code: "SESSION_REVOKED",
    message: "This login session is no longer active. Sign in again.",
  };
}
