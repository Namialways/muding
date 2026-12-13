# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Keep Compose
-keep class androidx.compose.** { *; }
-keep class kotlin.Metadata { *; }

# Keep Shizuku UserService and AIDL interface for cross-process instantiation
-keep class com.muding.android.service.ShizukuCaptureUserService { *; }
-keep interface com.muding.android.service.IShizukuCaptureService { *; }
-keep class com.muding.android.service.IShizukuCaptureService$** { *; }
