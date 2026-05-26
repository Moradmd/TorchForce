package dev.torchforce.bypass.hooks

import android.os.BatteryManager
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import dev.torchforce.bypass.HookLog
import dev.torchforce.bypass.ModulePrefs
import dev.torchforce.bypass.TorchState

/**
 * Spoofs battery capacity while the torch is active.
 * Covers public API and common framework internals used by camera / SystemUI.
 */
object BatteryHooks {
    private const val BATTERY_PROPERTY_CAPACITY = 4 // BatteryManager.BATTERY_PROPERTY_CAPACITY

    fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        hookGetIntProperty(lpparam)
        hookBatteryManagerInternal(lpparam)
        hookBatteryStatsLevel(lpparam)
        hookStickyIntentLevel(lpparam)
    }

    private fun hookGetIntProperty(lpparam: XC_LoadPackage.LoadPackageParam) {
        XposedHelpers.findAndHookMethod(
            BatteryManager::class.java,
            "getIntProperty",
            Int::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!shouldSpoof()) return
                    val propertyId = param.args[0] as Int
                    if (propertyId != BATTERY_PROPERTY_CAPACITY) return
                    val fake = ModulePrefs.fakeBatteryLevel()
                    param.result = fake
                    HookLog.d("BatteryManager.getIntProperty(CAPACITY) -> $fake")
                }
            }
        )
        HookLog.d("Hooked BatteryManager.getIntProperty")
    }

    /**
     * com.android.server.BatteryManagerInternal#getBatteryLevel() — used by system services.
     */
    private fun hookBatteryManagerInternal(lpparam: XC_LoadPackage.LoadPackageParam) {
        val candidates = listOf(
            "com.android.server.BatteryManagerInternal",
            "com.android.server.power.BatteryManagerInternal"
        )
        for (name in candidates) {
            try {
                val clazz = XposedHelpers.findClassIfExists(name, lpparam.classLoader) ?: continue
                XposedBridge.hookAllMethods(clazz, "getBatteryLevel", object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!shouldSpoof()) return
                        param.result = ModulePrefs.fakeBatteryLevel()
                    }
                })
                HookLog.d("Hooked $name.getBatteryLevel")
            } catch (t: Throwable) {
                HookLog.d("Skip $name: ${t.message}")
            }
        }
    }

    /**
     * BatteryStatsManager / BatteryStatsImpl level queries inside system_server.
     */
    private fun hookBatteryStatsLevel(lpparam: XC_LoadPackage.LoadPackageParam) {
        val classNames = listOf(
            "com.android.server.power.stats.BatteryStatsImpl",
            "com.android.internal.os.BatteryStatsImpl"
        )
        for (name in classNames) {
            try {
                val clazz = XposedHelpers.findClassIfExists(name, lpparam.classLoader) ?: continue
                for (methodName in listOf("getBatteryLevel", "getDischargeLevel")) {
                    XposedHelpers.findAndHookMethod(
                        clazz,
                        methodName,
                        object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                if (!shouldSpoof()) return
                                param.result = ModulePrefs.fakeBatteryLevel()
                            }
                        }
                    )
                }
                HookLog.d("Hooked battery stats level in $name")
            } catch (_: Throwable) {
                // OEM / version specific
            }
        }
    }

    /**
     * Some OEMs read LEVEL from the sticky ACTION_BATTERY_CHANGED Intent in a helper.
     */
    private fun hookStickyIntentLevel(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            XposedHelpers.findAndHookMethod(
                "com.android.server.BatteryService",
                lpparam.classLoader,
                "getBatteryLevel",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!shouldSpoof()) return
                        param.result = ModulePrefs.fakeBatteryLevel()
                    }
                }
            )
            HookLog.d("Hooked BatteryService.getBatteryLevel")
        } catch (_: Throwable) {
            // Not present on all builds
        }

        // Unisoc / Spreadtrum (Symphony Z60 Plus, many MTK-adjacent budget phones)
        try {
            XposedHelpers.findAndHookMethod(
                "com.unisoc.server.power.UnisocBatteryService",
                lpparam.classLoader,
                "getBatteryLevel",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!shouldSpoof()) return
                        param.result = ModulePrefs.fakeBatteryLevel()
                    }
                }
            )
            HookLog.d("Hooked UnisocBatteryService.getBatteryLevel")
        } catch (_: Throwable) {
        }

        // MIUI / HyperOS sometimes use a dedicated helper
        try {
            XposedHelpers.findAndHookMethod(
                "com.miui.server.power.MiuiBatteryService",
                lpparam.classLoader,
                "getBatteryLevel",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!shouldSpoof()) return
                        param.result = ModulePrefs.fakeBatteryLevel()
                    }
                }
            )
            HookLog.d("Hooked MiuiBatteryService.getBatteryLevel")
        } catch (_: Throwable) {
        }
    }

    private fun shouldSpoof(): Boolean =
        ModulePrefs.isEnabled() && TorchState.isTorchActive()
}
