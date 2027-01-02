# NEXO release-size rules.
# Keep this file intentionally small; Android/R8 default rules cover the platform.

# Ktor's optional JVM debugger detector references java.management, which is not
# part of the Android runtime and is not used by the app in production.
-dontwarn java.lang.management.**

# Optional OkHttp SSE internals referenced by the bundled SSE implementation.
-dontwarn okhttp3.internal.**

# Optional Reactor BlockHound integration metadata; Reactor is not used by NEXO.
-dontwarn io.netty.util.internal.Hidden$NettyBlockHoundIntegration

# Keep WebRTC KMP camera switcher and peer connection wrappers intact under R8.
-keep class com.shepeliev.webrtckmp.** { *; }
-keep class org.webrtc.** { *; }
-keep class com.cloudflare.realtimekit.self.** { *; }

