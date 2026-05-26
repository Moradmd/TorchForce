# Keep Xposed entry points
-keep class dev.torchforce.bypass.TorchBypassHook { *; }
-keep class dev.torchforce.bypass.** { *; }

# Xposed API is compile-only
-dontwarn de.robv.android.xposed.**
