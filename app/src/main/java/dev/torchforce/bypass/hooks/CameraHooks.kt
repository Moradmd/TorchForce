package dev.torchforce.bypass.hooks

import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import dev.torchforce.bypass.HookLog
import dev.torchforce.bypass.ModulePrefs
import dev.torchforce.bypass.TorchState

/**
 * Tracks torch on/off and bypasses low-battery checks in CameraManagerService stack.
 */
object CameraHooks {
    fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        hookClientCameraManager(lpparam)
        hookCameraManagerService(lpparam)
        hookCameraFlashlight(lpparam)
        hookOemCameraHelpers(lpparam)
    }

    /** Public API — track torch in every process that toggles it. */
    private fun hookClientCameraManager(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            XposedHelpers.findAndHookMethod(
                "android.hardware.camera2.CameraManager",
                lpparam.classLoader,
                "setTorchMode",
                String::class.java,
                Boolean::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!ModulePrefs.isEnabled()) return
                        val enable = param.args[1] as Boolean
                        if (enable) TorchState.onTorchEnabled() else TorchState.onTorchDisabled()
                        HookLog.d("CameraManager.setTorchMode enable=$enable")
                    }
                }
            )
            HookLog.d("Hooked CameraManager.setTorchMode (client)")
        } catch (t: Throwable) {
            HookLog.i("CameraManager client hook failed: ${t.message}")
        }

        // Legacy API
        try {
            XposedHelpers.findAndHookMethod(
                "android.hardware.Camera",
                lpparam.classLoader,
                "enableTorch",
                Boolean::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!ModulePrefs.isEnabled()) return
                        if (param.args[0] as Boolean) TorchState.onTorchEnabled() else TorchState.onTorchDisabled()
                    }
                }
            )
        } catch (_: Throwable) {
        }
    }

    private fun hookCameraManagerService(lpparam: XC_LoadPackage.LoadPackageParam) {
        val serviceNames = listOf(
            "com.android.server.camera.CameraManagerService",
            "com.android.server.camera.CameraService"
        )
        for (name in serviceNames) {
            try {
                val clazz = XposedHelpers.findClassIfExists(name, lpparam.classLoader) ?: continue
                XposedHelpers.findAndHookMethod(
                    clazz,
                    "setTorchMode",
                    String::class.java,
                    Boolean::class.javaPrimitiveType,
                    object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            if (!ModulePrefs.isEnabled()) return
                            val enable = param.args[1] as Boolean
                            if (enable) TorchState.onTorchEnabled() else TorchState.onTorchDisabled()
                        }
                    }
                )
                HookLog.d("Hooked $name.setTorchMode")
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * AOSP CameraFlashlight enforces TORCH_LOW_BATTERY_THRESHOLD (typically 15–20%).
     */
    private fun hookCameraFlashlight(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (!ModulePrefs.isBypassDirect()) return

        val classNames = listOf(
            "com.android.server.camera.CameraFlashlight",
            "com.android.server.camera.flashlight.CameraFlashlight"
        )
        for (name in classNames) {
            try {
                val clazz = XposedHelpers.findClassIfExists(name, lpparam.classLoader) ?: continue

                // Clear low-battery flag when torch is requested
                XposedHelpers.findAndHookMethod(
                    clazz,
                    "setTorchMode",
                    String::class.java,
                    Boolean::class.javaPrimitiveType,
                    object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            if (!ModulePrefs.isEnabled()) return
                            val enable = param.args[1] as Boolean
                            if (!enable) return
                            clearLowBatteryFlags(param.thisObject)
                        }
                    }
                )

                // updateBatteryStatus sets mBatteryLevel / mHasLowBattery
                for (method in listOf("updateBatteryStatus", "onBatteryChanged")) {
                    try {
                        XposedBridge.hookAllMethods(clazz, method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                if (!ModulePrefs.isEnabled() || !TorchState.isTorchActive()) return
                                clearLowBatteryFlags(param.thisObject)
                            }
                        })
                    } catch (_: Throwable) {
                    }
                }

                HookLog.d("Hooked CameraFlashlight bypass in $name")
            } catch (_: Throwable) {
            }
        }
    }

    private fun clearLowBatteryFlags(instance: Any) {
        val loader = instance.javaClass.classLoader
        for (fieldName in listOf("mHasLowBattery", "mLowBattery", "mIsLowBattery")) {
            try {
                XposedHelpers.setBooleanField(instance, fieldName, false)
            } catch (_: Throwable) {
            }
        }
        for (fieldName in listOf("mBatteryLevel", "mLastBatteryLevel")) {
            try {
                val current = XposedHelpers.getIntField(instance, fieldName)
                if (current < ModulePrefs.fakeBatteryLevel()) {
                    XposedHelpers.setIntField(instance, fieldName, ModulePrefs.fakeBatteryLevel())
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun hookOemCameraHelpers(lpparam: XC_LoadPackage.LoadPackageParam) {
        // Samsung OneUI
        hookBooleanMethodReturningFalse(
            lpparam,
            "com.samsung.android.camera.flashlight.FlashlightController",
            "isBatteryLevelLow"
        )
        // OPPO / Realme / ColorOS
        hookBooleanMethodReturningFalse(
            lpparam,
            "com.oplus.camera.flashlight.FlashlightManager",
            "isLowBattery"
        )
        hookBooleanMethodReturningFalse(
            lpparam,
            "com.coloros.camera.flashlight.FlashlightManager",
            "isLowBattery"
        )
    }

    private fun hookBooleanMethodReturningFalse(
        lpparam: XC_LoadPackage.LoadPackageParam,
        className: String,
        methodName: String
    ) {
        if (!ModulePrefs.isBypassDirect()) return
        try {
            val clazz = XposedHelpers.findClassIfExists(className, lpparam.classLoader) ?: return
            XposedHelpers.findAndHookMethod(clazz, methodName, object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!ModulePrefs.isEnabled()) return
                    if (TorchState.isTorchActive()) {
                        param.result = false
                    }
                }
            })
            HookLog.d("Hooked OEM $className.$methodName")
        } catch (_: Throwable) {
        }
    }
}
