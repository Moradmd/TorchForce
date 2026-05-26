package dev.torchforce.bypass.hooks

import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import dev.torchforce.bypass.HookLog
import dev.torchforce.bypass.ModulePrefs
import dev.torchforce.bypass.TorchState

/**
 * SystemUI flashlight tile and controllers (AOSP + common OEM forks).
 */
object SystemUiHooks {
    fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        hookFlashlightController(lpparam)
        hookFlashlightTile(lpparam)
        hookOemSystemUi(lpparam)
    }

    private fun hookFlashlightController(lpparam: XC_LoadPackage.LoadPackageParam) {
        val controllers = listOf(
            "com.android.systemui.statusbar.policy.FlashlightControllerImpl",
            "com.android.systemui.statusbar.policy.FlashlightController"
        )
        for (name in controllers) {
            try {
                val clazz = XposedHelpers.findClassIfExists(name, lpparam.classLoader) ?: continue

                // Track torch state from SystemUI path
                for (method in listOf("setFlashlight", "setTorchMode")) {
                    try {
                        XposedHelpers.findAndHookMethod(
                            clazz,
                            method,
                            Boolean::class.javaPrimitiveType,
                            object : XC_MethodHook() {
                                override fun beforeHookedMethod(param: MethodHookParam) {
                                    if (!ModulePrefs.isEnabled()) return
                                    if (param.args[0] as Boolean) TorchState.onTorchEnabled()
                                    else TorchState.onTorchDisabled()
                                }
                            }
                        )
                    } catch (_: Throwable) {
                    }
                }

                // Primary low-battery gate for QS tile
                hookLowBatteryMethods(clazz)

                HookLog.d("Hooked SystemUI flashlight controller: $name")
            } catch (_: Throwable) {
            }
        }
    }

    private fun hookLowBatteryMethods(clazz: Class<*>) {
        if (!ModulePrefs.isBypassDirect()) return

        val methodNames = listOf(
            "isLowBattery",
            "isBatteryLow",
            "isBatteryLevelLow",
            "shouldDisableForLowBattery"
        )
        for (methodName in methodNames) {
            try {
                XposedHelpers.findAndHookMethod(clazz, methodName, object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!ModulePrefs.isEnabled()) return
                        param.result = false
                        HookLog.d("${clazz.name}.$methodName -> false")
                    }
                })
            } catch (_: Throwable) {
            }
        }

        // Some builds use a threshold int compare inside updateBatteryStatus
        try {
            XposedBridge.hookAllMethods(clazz, "updateBatteryStatus", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!ModulePrefs.isEnabled()) return
                    for (field in listOf("mLowBattery", "mIsLowBattery", "mBatteryLow")) {
                        try {
                            XposedHelpers.setBooleanField(param.thisObject, field, false)
                        } catch (_: Throwable) {
                        }
                    }
                }
            })
        } catch (_: Throwable) {
        }
    }

    private fun hookFlashlightTile(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            val clazz = XposedHelpers.findClassIfExists(
                "com.android.systemui.qs.tiles.FlashlightTile",
                lpparam.classLoader
            ) ?: return

            XposedHelpers.findAndHookMethod(
                clazz,
                "handleClick",
                android.view.View::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!ModulePrefs.isEnabled()) return
                        // Optimistically mark active; controller will correct on failure
                        TorchState.onTorchEnabled()
                    }
                }
            )
            HookLog.d("Hooked FlashlightTile.handleClick")
        } catch (_: Throwable) {
        }
    }

    private fun hookOemSystemUi(lpparam: XC_LoadPackage.LoadPackageParam) {
        // MIUI / HyperOS
        bypassLowBatteryInClass(
            lpparam,
            "com.android.systemui.statusbar.policy.MiuiFlashlightController"
        )
        // OPPO / ColorOS SystemUI extensions
        bypassLowBatteryInClass(
            lpparam,
            "com.oplus.systemui.qs.tile.FlashlightTileService"
        )
    }

    private fun bypassLowBatteryInClass(lpparam: XC_LoadPackage.LoadPackageParam, className: String) {
        if (!ModulePrefs.isBypassDirect()) return
        try {
            val clazz = XposedHelpers.findClassIfExists(className, lpparam.classLoader) ?: return
            hookLowBatteryMethods(clazz)
            HookLog.d("OEM SystemUI hooks installed for $className")
        } catch (_: Throwable) {
        }
    }
}
