# NEXO Android — Starter Project

**Brand:** NEXO  
**Tagline:** Your World. Your People.  
**Package:** `com.nexo.community`  
**Version:** `0.1.0`

## Current status

This is the initial Android application foundation built with Kotlin and Jetpack Compose.

Implemented in this starter:
- NEXO visual identity and adaptive light/dark appearance toggle
- Bottom navigation shell
- Feed screen with sample posts
- Post composer UI preview
- Discover, Groups, Notifications and Profile screen placeholders
- Material 3 components and responsive Compose layouts

Not yet implemented:
- Real registration/login or social sign-in
- Backend API or database
- Live posts, comments, reactions or sharing
- Photo/video uploads
- Messaging, calls or push notifications
- Admin, moderation, payments or other advanced modules

The sample feed is explicitly demo content. UI controls that require a backend are not represented as completed functionality.

## Requirements

- Android Studio with Android SDK 35
- JDK 17
- Gradle 8.9-compatible environment (Android Gradle Plugin 8.7.3)

## Build

Open this folder in Android Studio, allow Gradle sync, then use:

```bash
./gradlew assembleDebug
```

If a Gradle wrapper is not present, let Android Studio generate/download the compatible Gradle wrapper, or run the build from an installed Gradle 8.9 environment.

Expected debug APK output:

`app/build/outputs/apk/debug/app-debug.apk`

## Next engineering milestones

1. Add backend contract and environment configuration.
2. Implement authentication, verification and account recovery.
3. Implement profiles, privacy and social connections.
4. Implement real feed, posts, comments, reactions and media storage.
5. Add messaging, notifications and groups.
6. Add events, memories and remaining product modules.
7. Implement administration, moderation, security and analytics.
8. Add integration, accessibility, security and performance tests.
9. Configure signing and release builds.

Do not ship a production release until authentication, authorization, privacy, backend integration and security testing are complete.
