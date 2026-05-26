package dev.torchforce.bypass

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.callbacks.XC_LoadPackage
import dev.torchforce.bypass.hooks.BatteryHooks
import dev.torchforce.bypass.hooks.CameraHooks
import dev.torchforce.bypass.hooks.FrameworkHooks
import dev.torchforce.bypass.hooks.SystemUiHooks

/**
 * LSPosed / Xposed entry point.
 *
 * Scope (see res/values/arrays.xml):
 * - android  → system_server (battery + camera services)
 * - com.android.systemui → QS flashlight tile
 *
 * Zygisk is handled by LSPosed; no separate Zygisk module is required.
 */
class TorchBypassHook : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName == "dev.torchforce.bypass") return

        val target = lpparam.packageName
        val isFramework = target == "android"
        val isSystemUi = target == "com.android.systemui"

        if (!isFramework && !isSystemUi) return

        ModulePrefs.init(target)
        if (!ModulePrefs.isEnabled()) {
            HookLog.i("Module disabled in prefs; skipping hooks in $target")
            return
        }

        HookLog.i("Loading TorchForce in $target")

        try {
            if (isFramework) {
                BatteryHooks.install(lpparam)
                CameraHooks.install(lpparam)
                FrameworkHooks.install(lpparam)
            }
            if (isSystemUi) {
                SystemUiHooks.install(lpparam)
                // SystemUI also uses BatteryManager in-process
                BatteryHooks.install(lpparam)
                CameraHooks.install(lpparam)
            }
            HookLog.i("TorchForce hooks installed in $target")
        } catch (t: Throwable) {
            HookLog.i("Hook install error in $target: ${t.message}")
        }
    }
}
