# ChargeGuard

Arm it while charging. If the charger is unplugged, the phone plays a max-volume alarm,
vibrates, and shows a full-screen red screen that only a fingerprint/face scan can dismiss
(biometric only, no PIN fallback).

## Build
1. Install Android Studio. File > Open > select this folder. Let Gradle sync (it generates the wrapper).
2. Build > Build APK(s). Output: app/build/outputs/apk/debug/app-debug.apk
   (or `gradle assembleDebug` from the command line with Gradle 8.7+).
3. Install on your phone, open the app, grant notifications.

## Setup on the phone
- Enroll a fingerprint or face (Settings > Security).
- App info > Battery > Unrestricted (otherwise some brands kill the service).
- Android 14+: allow full-screen notifications for the app.
- Arm only while plugged in.

## Limits (Android doesn't allow more)
- It can't replace the system lock screen. A thief can still hold the power button and
  power off, or reboot (the alarm re-arms on boot, but only after the phone is unlocked once).
- Turn on "Require PIN/biometric to power off" or find-my-device features where your phone offers them.
- Biometric prompt may appear over, not instead of, the keyguard on a locked phone.
