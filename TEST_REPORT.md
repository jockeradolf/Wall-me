# QA and security report — Neon Tilt Wallpaper v4

Date: 2027-01-01

## Static checks

Result: **9/9 PASS** via `python qa/static_audit.py`.

- Manifest has no `<uses-permission>` entries.
- Cleartext traffic is disabled.
- Android backup is disabled.
- Exported wallpaper service is guarded by `android.permission.BIND_WALLPAPER`.
- Wallpaper service export state is explicit.
- Sensor and render callbacks are stopped on surface destruction/teardown.
- Bitmap cleanup does not force lazy asset loading during teardown.
- Animation uses monotonic elapsed time.
- All nine pose assets exist.

## Not executed in this environment

- Gradle/Android APK compilation: **NOT RUN** — Gradle and Android SDK are not installed, and outbound DNS/network access is unavailable.
- Android Lint, R8, dependency vulnerability scan: **NOT RUN** — require Android build tooling/dependency resolution.
- Emulator and HONOR Magic V2 physical-device tests: **NOT RUN** — no Android emulator or connected device is available.
- Runtime penetration testing: **NOT RUN** — no installed build/device target is available.

## Risk notes

- The service is intentionally exported so Android's wallpaper manager can bind to it. It is protected by the platform `BIND_WALLPAPER` permission; do not remove that permission.
- There are no network, storage, camera, microphone, contacts, or location permissions and no third-party runtime libraries.
- Foldable-specific sensor-axis behavior can vary with display rotation and vendor firmware. Validate on both the cover and inner display; the current prototype uses the accelerometer's X axis as its lateral tilt input.
- The “fall” and “stand up” visuals are sprite pose changes plus screen transforms, not a physical 3D ragdoll simulation.

## Required device acceptance tests

On HONOR Magic V2, record Android/MagicOS build and API level, then test both displays, fold/unfold transitions, rotation, lock/unlock, tap debounce, strong/weak tilt, sensor absence, 15/60-minute battery/thermal behavior, and wallpaper picker persistence. A successful static audit is not device certification.
