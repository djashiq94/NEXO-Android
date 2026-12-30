from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

CERTIFICATE_SHA256 = re.compile(
    r"certificate SHA-256 digest:\s*([0-9a-fA-F:]+)",
    re.IGNORECASE,
)


def normalize_fingerprint(value: str) -> str:
    """Normalize a SHA-256 fingerprint to 64 uppercase hexadecimal characters."""
    return re.sub(r"[^0-9a-fA-F]", "", value).upper()


def verify_apksigner_report(expected: str, report: str) -> str:
    expected_digest = normalize_fingerprint(expected)
    if len(expected_digest) != 64:
        raise ValueError("Expected shared-key fingerprint is not a SHA-256 digest.")

    matches = CERTIFICATE_SHA256.findall(report)
    if not matches:
        raise ValueError("apksigner report contains no certificate SHA-256 digest.")

    actual_digests = [normalize_fingerprint(value) for value in matches]
    if any(len(value) != 64 for value in actual_digests):
        raise ValueError("apksigner report contains a malformed certificate SHA-256 digest.")
    if any(value != expected_digest for value in actual_digests):
        raise ValueError("APK signer certificate does not match the shared NEXO key.")
    return actual_digests[0]


def main() -> int:
    parser = argparse.ArgumentParser(description="Verify the APK signer matches the shared NEXO key.")
    parser.add_argument("--expected", required=True, help="Expected SHA-256 certificate fingerprint.")
    parser.add_argument("--report", required=True, type=Path, help="apksigner --print-certs report file.")
    args = parser.parse_args()

    report = args.report.read_text(encoding="utf-8", errors="replace")
    try:
        actual = verify_apksigner_report(args.expected, report)
    except ValueError as error:
        print(f"::error::{error}", file=sys.stderr)
        print(f"Expected shared-key SHA-256 fingerprint: {normalize_fingerprint(args.expected) or 'missing'}", file=sys.stderr)
        print("apksigner certificate report (first 40 lines):", file=sys.stderr)
        for line in report.splitlines()[:40]:
            print(line, file=sys.stderr)
        return 1

    print(f"APK signer certificate SHA-256 verified: {actual}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
