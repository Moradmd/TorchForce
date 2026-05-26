package dev.torchforce.bypass

import de.robv.android.xposed.XposedBridge

object HookLog {
    private const val TAG = "TorchForce"

    @JvmStatic
    fun d(message: String) {
        if (ModulePrefs.isDebugLog()) {
            XposedBridge.log("$TAG: $message")
        }
    }

    @JvmStatic
    fun i(message: String) {
        XposedBridge.log("$TAG: $message")
    }
}
