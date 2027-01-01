# Neon Tilt Wallpaper — v4 security and compatibility pass

A native Android live wallpaper prototype using nine pre-rendered character poses, tap-triggered firing animation, a procedural cracked-glass overlay, and accelerometer parallax/fall-recovery effects.

## v4 changes
- Corrected the idle sequence so the character does not continuously cycle through aiming and firing frames.
- Changed fall detection to use lateral tilt only, avoiding a false fall at startup caused by normal gravity on the portrait Y axis.
- Added safe surface lifecycle handling: frame callbacks and sensor registration stop when the surface is destroyed or wallpaper is hidden.
- Avoided decoding the full image set during teardown if it was never initialized; closes asset streams and recycles decoded bitmaps.
- Uses monotonic elapsed time for animation timing.
- Added graceful handling of surface recreation races.
- Hardened manifest defaults: backups disabled, cleartext traffic disabled, no network permissions, accelerometer optional, and wallpaper service protected by `BIND_WALLPAPER`.
- Explicit Java/Kotlin 17 bytecode target.

## Build APK
Open this project in Android Studio with Android SDK Platform 35 installed. Use JDK 17. Sync Gradle, then choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**. The debug APK is normally created at `app/build/outputs/apk/debug/app-debug.apk`.

## HONOR Magic V2 device test plan
The app is configured for Android API 23+ and target API 35. The actual Magic V2 firmware/API version must be confirmed on-device. Test both the cover display and inner foldable display:
1. Apply wallpaper from Android/HONOR wallpaper picker.
2. Verify no crash when folding/unfolding, rotating, locking/unlocking, and switching home screens.
3. Tilt left/right gently, then deliberately; ensure only a strong lateral tilt triggers the fall effect.
4. Tap the wallpaper and verify flash/crack effect; tap rapidly and verify debounce.
5. Leave wallpaper hidden/lock screen for 5 minutes; verify sensor/frame loop pauses and resumes.
6. Check thermal behavior and battery use after 15 and 60 minutes.

## Security review
- No INTERNET, storage, contacts, location, microphone, camera, or phone permissions are requested.
- No third-party SDKs, analytics, WebView, dynamic code loading, exported activities, broadcast receivers, or content providers are included.
- The only exported component is the wallpaper service and it requires the system `android.permission.BIND_WALLPAPER` permission.
- Backup and cleartext networking are disabled.

## Validation status
Static project and manifest checks can be run without a device. This workspace does not include Android SDK/Gradle or a connected HONOR Magic V2, and outbound network access is unavailable. Therefore no APK build, Android lint, emulator test, physical-device test, or runtime penetration test has been performed here. Do not treat this project as device-certified until those checks are completed.
