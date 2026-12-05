# NEXO End-to-End Encryption (E2EE) — Architecture and Audit

**Status:** Architecture proposal / audit only. **No E2EE implementation is enabled. No production schema, message behavior, key records, or UI claims were changed by this document.**  
**Audit date:** 5 December 2026  
**Android package:** `com.nexo.community`  
**Supabase project:** NEXO production project (read-only metadata/schema inspection for this audit)

> **Security claim policy:** NEXO must not describe messages, attachments, or calls as end-to-end encrypted until a complete client-side protocol implementation has passed interoperability, authorization, lifecycle, recovery, abuse and independent security review. Account MFA, HTTPS/TLS, Android Keystore session encryption, private Storage buckets and RLS are valuable controls, but none by itself provides E2EE.

## 1. Executive finding

The current app sends ordinary message text to the Supabase message RPC and stores attachment objects in the existing private message-media bucket. The `messages` table has a plaintext-capable `body` column; the `message_attachments` table records ordinary Storage bucket/path and media metadata. The Android `MessagingRepository` and `ChatScreen` contain no message encryption/decryption or protocol-state handling, and `app/build.gradle.kts` has no dedicated messaging cryptography/protocol dependency.

The app does have `NexoKeystoreCrypto`, which uses AES-GCM with an Android Keystore key. It is used by `NexoEncryptedSessionManager` to encrypt Supabase Auth access/refresh session data at rest in local SharedPreferences. This protects local session storage; it does **not** encrypt messages before they reach Supabase, and it is not an E2EE message protocol.

### Live Supabase audit

Read-only inspection of the live project found the following:

| Object | Live schema | Current state | Interpretation |
|---|---|---|---|
| `user_encryption_keys` | `user_id`, `device_id`, `key_id`, `public_key`, `algorithm` (default `X25519`), `key_version`, `revoked_at` | 0 rows | Public-key registry shape exists; no user's device key has been registered |
| `conversation_encryption_settings` | `conversation_id`, `encryption_enabled` (default false), `protocol` (default `NEXO-E2EE`), `key_version`, audit fields | 0 rows | No conversation is configured as encrypted; a protocol label is not an implementation |
| `conversation_key_envelopes` | `conversation_id`, `user_id`, `device_id`, `key_version`, `encrypted_key_material` | 0 rows | No conversation key envelope has been created |
| `messages` | `body text` remains present | 23 rows with non-null body at audit time | Existing text is not client-side encrypted by NEXO |
| `message_attachments` | Storage bucket/path, file name, MIME type, size and media metadata | 5 rows at audit time | The attachment record does not carry an E2EE ciphertext/protocol/key reference |

The three encryption tables have RLS enabled. At audit time there were no policies on these tables and neither `anon` nor `authenticated` had direct table SELECT/INSERT/UPDATE privileges. This is a **default-deny** state; do not add broad table policies or grants just to make the Android client access them. The intended access path needs a reviewed, least-privilege RPC/API contract.

Six live `SECURITY DEFINER` RPCs exist. Their current privilege check showed `anon_execute = false` and `authenticated_execute = true`:

| RPC | Existing check/behavior observed | Outstanding protocol gap |
|---|---|---|
| `nexo_encryption_register_public_key` | Requires an active device belonging to `auth.uid()`; validates key ID, public-key string and algorithm lengths; registers a public key | Algorithm is only length-checked (not allow-listed); no identity-key signature, proof of possession, protocol key-package/prekey or key-transparency verification |
| `nexo_encryption_get_conversation_public_keys` | Requires active conversation membership; returns active members' non-revoked public keys for active devices | No signed identity binding or verified-key status is returned |
| `nexo_encryption_get_my_key_envelopes` | Requires active conversation membership; returns envelopes for `auth.uid()` in that conversation | No client protocol state, envelope authentication or device recovery semantics |
| `nexo_encryption_set_conversation` | Requires active membership; only group admins can change a group's encryption setting; increments key version on update | Can set a flag/version but cannot create or validate a protocol session, ensure key coverage or guarantee rekeying |
| `nexo_encryption_store_key_envelope` | Requires active encrypted-conversation membership; requires an active recipient device with a non-revoked public key; checks current key version; stores opaque envelope bytes as text | Server cannot prove the envelope is cryptographically correct; there is no sender signature/key-package binding or post-membership-change epoch workflow |
| `nexo_encryption_revoke_public_key` | Revokes a key belonging to `auth.uid()` | Does not itself invalidate old envelopes, create new sessions or force all affected conversations to rotate keys |

All six functions use an empty `search_path` and check the authenticated user/membership/device context in the function body. This is a positive baseline, not a completed security audit. Any future changes must re-check function owners, grants, nested SECURITY DEFINER calls, active-session/AAL enforcement, RLS and storage boundaries.

### Project-wide Supabase Security Advisor context

A read-only Security Advisor snapshot taken on 5 December 2026 also reported:

- 40 project tables with RLS enabled but no policies (INFO). The three E2EE tables are among them. For those three, a separate privilege query confirmed that `anon` and `authenticated` have no direct SELECT/INSERT/UPDATE privileges, so this is currently a closed/default-deny configuration rather than evidence of public table exposure. Other tables require their own grants/RPC audit; do not generalize this result.
- 195 authenticated-callable `SECURITY DEFINER` functions (WARN). This is a generic linter signal, not proof that each function is unsafe. NEXO deliberately exposes several RPCs to authenticated users; each must be audited for identity, ownership, membership, active-session/AAL, fixed search path and least-privilege grants. The six E2EE RPCs were inspected individually for their main user/device/membership guards, but still require adversarial SQL tests and security review.
- Supabase Auth leaked-password protection was reported disabled (WARN). This is a separate account-security backlog item; it was not changed during the E2EE audit because enabling it affects signup/password-update acceptance and needs its own configuration and regression test plan.


No corresponding encryption migration files or Android call sites for these RPCs were found in the current tracked `main` tree. Treat the live schema/functions as **database-side groundwork that has not been reconciled into the repository migration source of truth**. Export/reconcile them through the normal migration workflow before modifying them; do not hand-edit production objects.

## 2. Security goals and trust boundaries

### Goals

1. Only the intended, currently authorized participant devices can recover plaintext message content and attachment contents.
2. The delivery service, database, object storage, push service and routine operators receive ciphertext, not message plaintext or attachment keys.
3. Support asynchronous delivery, multiple devices per user, offline recipients, out-of-order/duplicate delivery and safe state recovery.
4. Provide authenticated identity/key changes, user-verifiable safety numbers or QR fingerprints, and clear alerts when a contact's identity key changes.
5. Provide forward secrecy and a defined post-compromise recovery story through an established ratcheting/group protocol.
6. Remove a departed, blocked or revoked device from future key epochs; do not retroactively claim that a recipient who already received plaintext can be made to forget it.
7. Keep authorization, account status, blocks, restrictions, group membership, message requests and rate limits enforced on the server independently of message encryption.

### Explicit non-goals / residual metadata

E2EE does not automatically hide who communicates with whom, conversation membership, timestamps, delivery/read events, attachment sizes, network addresses or message frequency. Those remain metadata unless a separate, reviewed privacy design reduces them.

E2EE cannot protect content after a participant's device is compromised, unlocked and controlled by an attacker, or after a participant deliberately exports, screenshots or forwards plaintext. Server-side backups of plaintext must not exist in an E2EE mode. Push notification bodies must be generic and must never include plaintext messages.

Calling encryption is a separate design. The existing Cloudflare RealtimeKit/SFU call path must not be described as E2EE unless media-frame encryption and key distribution are separately implemented and independently validated end to end.

## 3. Protocol selection — decision still open

**Do not implement a home-grown handshake, ratchet, key derivation scheme, group-key distribution or serialization format.** Select an established protocol and a maintained implementation with a documented security model, interoperable test vectors, reproducible builds, licensing clarity, Android support and a support/upgrade path.

Candidates to evaluate in a contained proof of concept:

- **One-to-one asynchronous messaging:** the Signal design family uses an asynchronous initial key agreement (PQXDH in the current published specification) followed by the Double Ratchet. The ratchet derives new message keys and is intended to provide forward secrecy and recovery properties. The official `libsignal` repository exposes Java APIs backed by Rust and publishes an Android artifact, but its maintainers explicitly say external use is unsupported and APIs/implementations may change. That makes it a candidate for technical study, **not an automatic production dependency**.
- **Group conversations:** IETF MLS (RFC 9420) specifies asynchronous group key establishment, group membership epochs, forward secrecy and post-compromise security. RFC 9750 describes the architecture for deploying MLS. A maintained, compatible Android/Kotlin implementation must be identified and validated before selecting it.
- **Unified protocol option:** evaluate whether a suitable MLS implementation can safely and efficiently serve both direct conversations (two-member MLS groups) and larger group conversations. Compare it with a hybrid pairwise/MLS design; do not choose two protocol families without an explicit migration/interoperability plan.

### Library qualification gate

Before adding a dependency, produce a written comparison covering:

- Maintainer, release cadence, security response process, supported protocol revision and known advisories.
- Android Java/Kotlin API stability, Rust/JNI/native requirements, ABI coverage for `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`, minimum SDK 26, JDK/NDK toolchain compatibility and release APK size impact.
- License and redistribution requirements; supported use outside the library maintainer's own application.
- Persistent protocol-state format, database migration/versioning, crash-safe transactions, concurrent sending/receiving and multi-device operation.
- Cross-implementation test vectors and independent review history.
- Recovery, key transparency, identity verification and account/device revocation support.
- No release dependency may be added until a small isolated prototype compiles for all four ABIs and its interoperability tests pass.

## 4. Proposed key and device model

Keep account identity, device identity, protocol session state and message/attachment keys separate.

1. **Account identity root:** an account-level signing identity used to authenticate devices. Its private material must not be stored on the NEXO server. The exact algorithm/format is selected by the qualified protocol implementation.
2. **Device identity:** each registered device gets a distinct protocol identity and a signing binding to the account identity. A device public key must be authenticated as belonging to that account; an arbitrary public-key upload is not sufficient.
3. **Protocol key material:** one-time/rotating prekeys or MLS KeyPackages are generated and consumed/rotated according to the selected protocol. Public material can be stored server-side; private protocol state must remain on participant devices.
4. **Local protection:** use Android Keystore for non-exportable wrapping/signing keys where supported and for encrypting persisted protocol state. If the protocol requires software-managed private keys, encrypt them at rest with a Keystore-protected wrapping key. Do not assume every protocol curve/key type is hardware-backed on every supported Android device; detect actual security level/capability and fail safely.
5. **Conversation state:** maintain a protocol/session identifier and version, ratchet or MLS epoch state, replay/duplicate protection, and a clear mapping between conversation membership and cryptographic participants.
6. **Message key lifecycle:** derive a fresh per-message key from the protocol state, use an authenticated-encryption mode, and securely discard no-longer-needed message/chain keys in accordance with the protocol. Do not persist a single permanent conversation AES key and reuse it indefinitely.

### Device inventory and verification

- A new device must publish a protocol key package only after authenticating its account identity.
- Existing trusted devices should approve or securely transfer trust to a new device; a server-side session login alone must not make a device silently trusted for E2EE.
- Contacts need a safety-number/QR comparison or an equally strong verification path.
- Identity-key changes, reinstallation, lost devices, restored backups and new devices must trigger clear UI and security events.
- Device removal/revocation must update the protocol state and rotate conversation keys for remaining participants.

## 5. Direct and group conversation lifecycle

### Direct messages

1. Fetch the recipient's authenticated, active device key packages using a scoped API.
2. Verify the recipient identity binding and any key-transparency proof before establishing a session.
3. Establish the asynchronous session using the selected audited protocol.
4. Encrypt plaintext and authenticated metadata on the sender device. Store only protocol ciphertext/header and essential delivery metadata.
5. Recipient devices decrypt locally and update protocol state atomically with successful processing.
6. Handle replay, out-of-order messages, skipped-key limits, duplicate delivery, device offline state and protocol-state rollback according to the protocol specification.

### Group messages

Use an authenticated group protocol with explicit membership epochs. Adding/removing a participant, losing a device, revoking a device, changing a member's key or detecting compromise must create and distribute a new group epoch. New epoch keys must not be available to removed members. Define whether a newly added member can read any historical messages; default to **no historical access** unless the group explicitly and securely chooses otherwise.

### Message transport/database representation

For an E2EE-enabled conversation, the server must never receive plaintext in `messages.body`. The implementation will need a versioned payload contract (exact field names deferred until library/protocol selection) for protocol identifier/version, ciphertext, authenticated protocol headers, sender-device identity and required non-secret metadata.

- Existing unencrypted conversations remain clearly marked unencrypted. Do not silently label old plaintext rows as encrypted.
- When encryption is enabled, all clients participating in that conversation must advertise protocol support and complete key establishment before sending an encrypted-mode message.
- Prevent mixed plaintext/ciphertext fallbacks that silently downgrade a protected conversation. A downgrade or unsupported-device state must be explicit and block secure-mode sending rather than falling back invisibly.
- Search, previews, message forwarding, edit/delete, reply, reactions, receipts, pin/star, disappearing messages and moderation/reporting require explicit E2EE-compatible designs. Server-side search and content moderation cannot inspect ciphertext; use client-side search and abuse-report flows where the user deliberately submits decrypted evidence.

## 6. Attachment and voice-message encryption

1. Generate a fresh random data-encryption key per attachment (or per bounded encrypted chunk set) on the sender device.
2. Encrypt the file locally using the selected protocol's reviewed AEAD construction; bind conversation ID, attachment ID, content type, size, and chunk index/version as authenticated associated data where appropriate.
3. Encrypt filenames, captions, MIME details, thumbnails and duration metadata when those fields would reveal sensitive content. Do not leave plaintext thumbnail previews or audio waveforms in object storage.
4. Wrap the attachment data key to the recipient devices using the conversation protocol; never upload the data key itself.
5. Upload ciphertext only to the existing private Storage bucket. The server may store ciphertext size/hash and non-sensitive routing metadata.
6. Recipients download ciphertext using normal membership-authorized short-lived URLs and decrypt locally after authenticating the envelope.
7. Support resumable encrypted chunk uploads/downloads, tamper detection, retry and signed-URL refresh without reusing an AEAD nonce/key pair.
8. Treat voice notes, video thumbnails, shared albums, forwarded attachments and media in notifications as part of the same encryption boundary.

## 7. Recovery, backup and compromise response

Recovery is an explicit product/security decision, not a server-side password reset.

- **Preferred baseline:** secure device-to-device transfer from an already trusted device, authenticated by the account identity and an explicit user approval ceremony.
- **Optional user-controlled recovery:** a high-entropy recovery secret or passphrase-derived wrapping key can protect an encrypted backup. The server stores only the encrypted backup; the server must never hold the recovery secret or plaintext account/message keys. Recovery must be designed against offline guessing and include rate limiting where a server-mediated attempt exists.
- **Recovery loss:** users must be told that loss of all trusted devices and the recovery secret may make historical E2EE content unrecoverable. Do not imply that a normal email/password reset restores encryption keys.
- **Device compromise/revocation:** revoke device identity and server sessions; reject its future key packages; advance every affected direct/group session or MLS epoch; show affected contacts a key-change warning; audit completion.
- **Algorithm compromise/version change:** specify a protocol-version migration and force fresh sessions/epochs. Do not mutate serialized state in place without a reversible migration and compatibility matrix.

## 8. Server-side authorization and Supabase requirements

The existing encryption tables are currently default-denied and the six current RPCs are authenticated-only. Preserve that posture until a full API contract has been threat-modeled.

For future changes:

- Keep direct table privileges revoked for `anon` and `authenticated` unless a documented use case requires a narrowly scoped policy. Prefer narrowly scoped RPCs or service-internal functions with strong `auth.uid()`, active-session, AAL and membership checks.
- Keep every SECURITY DEFINER function's search path fixed/empty, schema-qualify objects, audit its owner and every callable nested function, and explicitly grant only the required roles.
- Enforce sender/recipient device membership, active-device state, current protocol epoch/version, group membership and revoked key status on every key-envelope operation.
- Verify key packages/signatures/identity bindings on clients. Server-side storage of an uploaded `public_key` string is not proof that it belongs to the claimed person.
- Add rate limits and abuse controls for registration, key retrieval, envelope distribution and epoch changes.
- Trigger rekey on group membership changes, block/removal where required, device revocation and account compromise. Ensure a stale envelope cannot restore access to a previous epoch.
- Keep the key/envelope schema and functions represented in checked-in, ordered SQL migrations. Current live DB objects were not found in the tracked migration files; reconcile this drift before extending the schema.
- Never place private keys, recovery secrets or plaintext message data in Edge Function logs, diagnostics, crash reports, analytics, push payloads or support traces.

## 9. Implementation phases and acceptance gates

| Stage | Deliverable | Exit criteria |
|---|---|---|
| 0 — Audit and threat model | Current-state inventory, explicit security goals, metadata analysis and misuse cases | Security reviewer signs off threat model; current plaintext/E2EE boundaries documented |
| 1 — Protocol/library spike | Minimal isolated Android prototype for direct and group protocol candidates | Supported license/API, reproducible four-ABI build, cross-implementation test vectors, persistence/restart and offline tests pass |
| 2 — Device/key foundation | Authenticated device identities, public key packages, verification UI, protected local protocol state, restricted server APIs | Multi-device registration, key replacement/revocation, RLS/RPC grants and negative authorization tests pass |
| 3 — One-to-one encrypted text | Client encrypt/decrypt, ratchet state, ciphertext transport, explicit E2EE UI | Database/Storage contain no plaintext for protected test chats; two-account/multi-device tamper/replay/offline tests pass |
| 4 — Media and voice | Per-attachment keys, encrypted media, thumbnails and voice payloads | Storage only contains ciphertext; tampering, retry/resume and signed-URL paths cannot reveal plaintext |
| 5 — Group E2EE | Authenticated group protocol/epochs, joins/leaves/removal and key rotation | Removed members cannot decrypt new-epoch messages; newly added members get only the chosen history policy |
| 6 — Recovery and operational hardening | Trusted-device transfer, optional user-held recovery, alerts and migration | Loss/revoke/restore scenarios pass; security and privacy review complete |
| 7 — Limited rollout | Clearly labeled opt-in E2EE test cohort with rollback and no downgrade | Independent penetration/protocol review; privacy review; production incident/rollback plan; two-account and multi-device device acceptance |

**Release gate:** Do not mark E2EE complete or display a lock/“end-to-end encrypted” claim until Stages 0–7, including independent review, pass. Transport TLS, account MFA, local session encryption, RLS, or the existence of the current schema/RPCs do not satisfy this gate.

## 10. Required security test matrix

- Direct two-account setup; identity key/fingerprint verification; wrong-key substitution; key change warning.
- Three or more participants; add, remove, leave, block, restrict and device revocation; new epoch behavior.
- Offline recipient; duplicate, replayed, delayed and out-of-order ciphertext; skipped-key limit; concurrent sends on two devices.
- App crash/process death during encrypt/decrypt and state persistence; app reinstall; multi-account switch; secure device transfer.
- Corrupt ciphertext, altered authenticated metadata, truncated payload, nonce misuse and old/revoked envelope rejection.
- Attachment ciphertext-only Storage inspection; MIME/filename/thumbnail metadata privacy; tampered chunk and interrupted upload.
- Server/RLS/Storage negative tests: non-member, removed member, blocked member, revoked device, AAL1, revoked session and anonymous requests.
- Database/Edge Function/push/analytics/diagnostic/log inspection to prove plaintext and private key material are absent.
- Protocol version migration, old-client handling and downgrade attempts.
- Independent cryptographic implementation/protocol review and documented residual risks.

## 11. Source and standards references

- [RFC 9420 — The Messaging Layer Security (MLS) Protocol](https://www.rfc-editor.org/rfc/rfc9420.html): group key establishment, membership epochs, forward secrecy and post-compromise security.
- [RFC 9750 — The Messaging Layer Security Architecture](https://www.rfc-editor.org/rfc/rfc9750.html): architecture and deployment considerations for MLS.
- [Signal Double Ratchet specification](https://signal.org/docs/specifications/doubleratchet/): asynchronous one-to-one ratcheting and per-message key derivation.
- [Signal PQXDH specification](https://signal.org/docs/specifications/pqxdh/): asynchronous initial key agreement.
- [Signal libsignal repository](https://github.com/signalapp/libsignal): Java/Android distribution information and explicit external-use/API stability limitations.
- [Android Keystore system](https://developer.android.com/privacy-and-security/keystore): local key protection and non-exportable key capabilities.

## 12. Current conclusion

NEXO has **E2EE schema/API groundwork only**, not an end-to-end encrypted messaging implementation. The live key tables are empty and default-denied; the current app sends plaintext-capable message bodies and does not invoke the key RPCs. The next safe step is protocol/library qualification and migration reconciliation, not flipping `encryption_enabled`, granting direct table access, or changing the current messaging UI.
