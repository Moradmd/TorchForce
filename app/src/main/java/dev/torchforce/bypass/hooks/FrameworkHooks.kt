package dev.torchforce.bypass.hooks

import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import dev.torchforce.bypass.HookLog
import dev.torchforce.bypass.ModulePrefs
import dev.torchforce.bypass.TorchState

/**
 * Optional PowerManager / LightsService restrictions on some OEM builds.
 */
object FrameworkHooks {
    fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (!ModulePrefs.isBypassDirect()) return
        hookPowerManagerService(lpparam)
        hookLightsService(lpparam)
        hookBatterySaverPolicy(lpparam)
    }

    private fun hookPowerManagerService(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            val clazz = XposedHelpers.findClassIfExists(
                "com.android.server.power.PowerManagerService",
                lpparam.classLoader
            ) ?: return

            for (methodName in listOf(
                "isLightDeviceIdleMode",
                "shouldDisableFlashlight",
                "isFlashlightDisabled"
            )) {
                try {
                    XposedHelpers.findAndHookMethod(clazz, methodName, object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            if (!ModulePrefs.isEnabled() || !TorchState.isTorchActive()) return
                            param.result = false
                        }
                    })
                } catch (_: Throwable) {
                }
            }
            HookLog.d("Hooked PowerManagerService flashlight guards")
        } catch (_: Throwable) {
        }
    }

    private fun hookLightsService(lpparam: XC_LoadPackage.LoadPackageParam) {
        val classes = listOf(
            "com.android.server.lights.LightsService",
            "com.android.server.lights.LightsManagerService"
        )
        for (name in classes) {
            try {
                val clazz = XposedHelpers.findClassIfExists(name, lpparam.classLoader) ?: continue
                for (methodName in listOf("setTorchMode", "setFlashlight")) {
                    try {
                        XposedHelpers.findAndHookMethod(
                            clazz,
                            methodName,
                            object : XC_MethodHook() {
                                override fun beforeHookedMethod(param: MethodHookParam) {
                                    if (!ModulePrefs.isEnabled()) return
                                    // Best-effort: allow torch requests when active spoof is on
                                    TorchState.onTorchEnabled()
                                }
                            }
                        )
                    } catch (_: Throwable) {
                    }
                }
                HookLog.d("Hooked $name torch methods")
            } catch (_: Throwable) {
            }
        }
    }

    private fun hookBatterySaverPolicy(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            val clazz = XposedHelpers.findClassIfExists(
                "com.android.server.power.batterysaver.BatterySaverPolicy",
                lpparam.classLoader
            ) ?: return

            XposedHelpers.findAndHookMethod(
                clazz,
                "shouldRestrictFlashlight",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!ModulePrefs.isEnabled() || !TorchState.isTorchActive()) return
                        param.result = false
                    }
                }
            )
            HookLog.d("Hooked BatterySaverPolicy.shouldRestrictFlashlight")
        } catch (_: Throwable) {
        }
    }
}
