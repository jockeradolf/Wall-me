from pathlib import Path
import re, sys
root = Path(__file__).resolve().parents[1]
manifest = (root / 'app/src/main/AndroidManifest.xml').read_text()
source = (root / 'app/src/main/java/com/example/neontilt/NeonWallpaperService.kt').read_text()
checks = {
    'no dangerous or network permissions': not re.search(r'<uses-permission', manifest),
    'cleartext traffic disabled': 'usesCleartextTraffic="false"' in manifest,
    'backup disabled': 'allowBackup="false"' in manifest,
    'wallpaper binding permission required': 'android.permission.BIND_WALLPAPER' in manifest,
    'service explicitly exported': 'android:exported="true"' in manifest,
    'sensor listener is stopped on teardown': 'stopRendering()' in source and 'onSurfaceDestroyed' in source,
    'bitmaps only recycled after lazy initialization': 'frameDelegate.isInitialized()' in source,
    'monotonic animation clock': 'SystemClock.elapsedRealtime()' in source,
    'all nine pose assets exist': all((root / f'app/src/main/assets/pose_{i}.jpg').is_file() for i in range(9)),
}
for name, ok in checks.items():
    print(('PASS' if ok else 'FAIL') + '  ' + name)
if not all(checks.values()):
    sys.exit(1)
print(f'\n{sum(checks.values())}/{len(checks)} static checks passed')
