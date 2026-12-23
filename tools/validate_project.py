#!/usr/bin/env python3
"""Validate the current native Android Qandil project layout and release invariants."""
from __future__ import annotations

import re
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path.cwd()
ANDROID = ROOT / "native-android"
APP = ANDROID / "app"
JAVA = APP / "src/main/java/com/example/weather"
MANIFEST_PATH = APP / "src/main/AndroidManifest.xml"
GRADLE_PATH = APP / "build.gradle.kts"

required_files = [
    MANIFEST_PATH,
    GRADLE_PATH,
    JAVA / "MainActivity.kt",
    JAVA / "WeatherApi.kt",
    JAVA / "WeatherModels.kt",
    JAVA / "WeatherRepository.kt",
    JAVA / "SunPathCalculator.kt",
    JAVA / "AppUpdater.kt",
    APP / "src/main/res/drawable/ic_launcher.xml",
    APP / "src/main/res/drawable-nodpi/ic_launcher_asset.webp",
    ROOT / ".github/workflows/build-apk.yml",
]
missing = [str(path.relative_to(ROOT)) for path in required_files if not path.is_file()]
if missing:
    raise SystemExit("Required native Android project files are missing: " + ", ".join(missing))

manifest = ET.parse(MANIFEST_PATH).getroot()
app = manifest.find("application")
if app is None:
    raise SystemExit("AndroidManifest.xml has no application element")

android_ns = "{http://schemas.android.com/apk/res/android}"
permissions = {node.get(android_ns + "name") for node in manifest.findall("uses-permission")}
gradle = GRADLE_PATH.read_text(encoding="utf-8")
activity = (JAVA / "MainActivity.kt").read_text(encoding="utf-8")
api = (JAVA / "WeatherApi.kt").read_text(encoding="utf-8")
models = (JAVA / "WeatherModels.kt").read_text(encoding="utf-8")
sun_path = (JAVA / "SunPathCalculator.kt").read_text(encoding="utf-8")
workflow = (ROOT / ".github/workflows/build-apk.yml").read_text(encoding="utf-8")

version_name = re.search(r"""\bversionName\s*=\s*["']([^"']+)["']""", gradle)
version_code = re.search(r"""\bversionCode\s*=\s*(\d+)""", gradle)
min_sdk = re.search(r"minSdk\s*=\s*(\d+)", gradle)
checks = {
    "Native application ID remains stable": 'applicationId = "com.example.weather"' in gradle,
    "Android version metadata is valid": bool(version_name and version_code and int(version_code.group(1)) > 0),
    "Minimum Android version is API 26 or newer": bool(min_sdk and int(min_sdk.group(1)) >= 26),
    "Internet and network-state permissions are declared": {
        "android.permission.INTERNET",
        "android.permission.ACCESS_NETWORK_STATE",
    } <= permissions,
    "Location permissions are declared": bool(
        {"android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_COARSE_LOCATION"} & permissions
    ),
    "Notification permission is declared": "android.permission.POST_NOTIFICATIONS" in permissions,
    "Cleartext traffic remains disabled": app.get(android_ns + "usesCleartextTraffic", "false") == "false",
    "RTL layout support is enabled": app.get(android_ns + "supportsRtl", "false") == "true",
    "Native Compose entry point is present": "QandilWeatherApp()" in activity and "setContent" in activity,
    "Weather fetch uses cancellable requests": "requestJsonCancellable(forecastUrl)" in api,
    "Optional weather requests preserve coroutine cancellation": "catch (cancelled: CancellationException)" in api,
    "Missing precipitation is kept nullable": "precipitationMm = precipitation.finiteDoubleAt(index)?.coerceAtLeast(0.0)" in api
        and "val precipitationMm: Double? = null" in models,
    "Sun path uses city timezone": "ZoneId.of(timezone)" in sun_path and "sunPathProgress(" in activity,
    "Sun marker respects physical left-to-right canvas coordinates": ".absoluteOffset(x = sunX, y = sunY)" in activity,
    "Persian and Latin setting samples are independent of global digit preference": "preserveOptionDigits = true" in activity
        and "formatSettingsOptionLabel(label, preserveDigits)" in activity
        and "internal fun formatSettingsOptionLabel(value: String, preserveDigits: Boolean)" in activity,
    "Weekly high/low chart has colored ranges and smooth trends": "highPoints.zip(lowPoints)" in activity
        and "fun smoothLine(points: List<Offset>): Path" in activity,
    "GitHub release retention is capped at three": "latest three published releases" in workflow
        and "reverse | .[3:]" in workflow,
    "APK publishing is isolated from build permissions": "jobs:" in workflow
        and "  build:" in workflow and "  publish:" in workflow
        and "persist-credentials: false" in workflow,
}
for label, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}: {label}")

failed = [label for label, passed in checks.items() if not passed]
if failed:
    raise SystemExit("Native Android project validation failed: " + "; ".join(failed))

print(f"Native Qandil project validation passed ({version_name.group(1)}, versionCode {version_code.group(1)}).")
