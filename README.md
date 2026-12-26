

### 26 December 2026 — Semantic dependency graph extended

- Extended [Semantic Auth, Storage and Platform Dependency Review](docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md) with source-traced story audience/media authorization and session-revocation/MFA request chains.
- Story access transitively depends on owner/viewer profile status, reciprocal blocks, friendship orientation, follower direction, and Storage object owner/size metadata. Story feed and Storage path authorization share the audience helper.
- Session revocation depends on signed JWT session_id plus live auth.sessions state, and mutates device registration and security-event records. The final pre-request hook is later moved into the private schema; migration-order review must use the final function definition.
- These are source-level findings only. No PostgreSQL suite, Auth API, Storage API, Realtime, cron or worker runtime test was executed. The semantic graph remains partial and the milestone remains OPEN.
