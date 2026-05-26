# TorchForce — LSPosed low-battery flashlight bypass

Keeps the LED torch on when the real battery is below ~15% by spoofing reported capacity while the torch is active and bypassing common framework / SystemUI low-battery gates.

## Requirements

- Rooted device with **LSPosed** (Zygisk or Riru)
- Android **11–15** (API 30+)
- Scope enabled for:
  - **System Framework** (`android`)
  - **System UI** (`com.android.systemui`)

## Install

1. Build: `./gradlew :app:assembleRelease`
2. Install APK: `app/build/outputs/apk/release/app-release.apk`
3. Open **LSPosed Manager** → enable **TorchForce**
4. Set scope: `android` + `com.android.systemui` (defaults in manifest)
5. Reboot
6. Open the TorchForce app to adjust settings (optional)

## How it works

| Layer | Hook |
|--------|------|
| Battery | `BatteryManager.getIntProperty(CAPACITY)`, `BatteryService.getBatteryLevel`, internal `BatteryManagerInternal` |
| Camera | `CameraManager.setTorchMode`, `CameraManagerService`, `CameraFlashlight` low-battery fields |
| SystemUI | `FlashlightController.isLowBattery*` → `false`, torch state tracking |
| Framework | `BatterySaverPolicy.shouldRestrictFlashlight`, optional `PowerManagerService` guards |

While the torch is **on**, reported capacity is raised to your configured fake level (default **30%**). Direct bypass hooks clear OEM `mHasLowBattery` flags where possible.

## Preferences

| Setting | Default | Description |
|---------|---------|-------------|
| Enable module | on | Master switch |
| Fake battery level | 30% | Spoofed % while torch active (25–100) |
| Direct bypass hooks | on | SystemUI / CameraFlashlight / saver policy bypass |
| Debug logging | off | Xposed log tag `TorchForce` |

## Debugging

```bash
adb logcat -s LSPosed-Bridge | findstr TorchForce
```

Enable **Debug logging** in the app, toggle the torch, and confirm hooks load after reboot.

## Safety

- **Hardware risk**: Running the LED at very low state of charge increases risk of abrupt shutdown, cell stress, and heat.
- **Not a charger replacement**: This does not increase available energy; it only bypasses software limits.
- **OEM variance**: Samsung, Xiaomi (HyperOS/MIUI), OPPO/Realme/ColorOS, and OneUI may need extra scope entries (e.g. `com.miui.systemui`, `com.samsung.android.systemui`) if your build uses a forked SystemUI package name.
- **Warranty / banking apps**: Xposed modules can affect SafetyNet / Play Integrity; use a separate profile if needed.

## Symphony Z60 Plus (Android 12, Unisoc T616)

1. Root + **LSPosed** (Zygisk) install করুন  
2. `app-debug.apk` বা release APK ইন্সটল করুন  
3. LSPosed → **TorchForce** চালু → scope: **android**, **com.android.systemui**  
4. **Reboot**  
5. TorchForce অ্যাপ খুলে সেটিংস ঠিক করুন  
6. ব্যাটারি ১৫% এর নিচে ফ্ল্যাশলাইট টেস্ট করুন  

অ্যাপ খুললে ক্র্যাশ হলে পুরনো APK আনইন্সটল করে নতুন `1.0.1-z60` বিল্ড ইন্সটল করুন (সহজ AppCompat UI)।

## Device-specific tips

| OEM | Extra steps |
|-----|-------------|
| **MIUI / HyperOS** | Add scope for `com.miui.securitycenter` if torch still blocked; check `MiuiBatteryService` hooks in log |
| **Samsung OneUI** | May need scope `com.samsung.android.systemui`; some builds check in `com.samsung.android.camera` |
| **OPPO / Realme / ColorOS** | Try scope `com.oplus.systemui` or `com.coloros.systemui` if QS tile still disabled |
| **Stock AOSP / Pixel** | Default scope is usually sufficient |

## Project layout

```
app/src/main/
├── assets/xposed_init
├── java/dev/torchforce/bypass/
│   ├── TorchBypassHook.kt      # IXposedHookLoadPackage entry
│   ├── TorchState.kt
│   ├── ModulePrefs.kt
│   ├── HookLog.kt
│   ├── hooks/
│   │   ├── BatteryHooks.kt
│   │   ├── CameraHooks.kt
│   │   ├── SystemUiHooks.kt
│   │   └── FrameworkHooks.kt
│   └── ui/MainActivity.kt
├── AndroidManifest.xml         # xposedmodule + scope metadata
└── res/values/arrays.xml       # xposed_scope
```

## License

Use at your own risk. No warranty.
