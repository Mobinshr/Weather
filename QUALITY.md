# Quality Assurance Standard

This repository contains the native Android version of Qandil Weather.

## Automated checks

The **Quality Gate** workflow runs for pull requests targeting `main`, every push to `main`, and manual dispatch. The check is named **Quality Gate / quality**.

- Validate the current native Android project layout, manifest permissions, timezone-aware sun path, cancellation-safe weather requests, and release-retention workflow.
- Validate `versionName` and `versionCode` directly from `native-android/app/build.gradle.kts`.
- Test forecast-validation metrics and retry behavior.
- Run the TypeScript weather-core compatibility tests.
- Run native Kotlin unit tests, compile the app, and build a debug APK.
- Run an Android 10 emulator startup smoke test.
- The release workflow separately builds the signed APK and verifies its package, version, and permanent signing certificate before publishing.

## Project-specific automated commands

- `python3 tools/validate_project.py`
- `python3 -m unittest discover -s tools -p 'test_forecast_validation.py' -v`
- `npm run build:core`
- `npm run test:core`
- `npm run test:city-search`
- `npm run test:runtime`
- `gradle -p native-android :app:testDebugUnitTest`
- `gradle -p native-android :app:assembleDebug`

## Manual device checks still required

These checks cannot be fully simulated by GitHub-hosted CI:

- GPS freshness, Persian/English/Sorani city search, and switching between saved cities.
- Sunrise/sunset marker position against the selected city's local clock, including before sunrise and after sunset.
- Five-minute refresh, offline cache, and returning from airplane mode.
- Rain notifications, notification permission, background execution, and WorkManager under battery restrictions.
- Scroll smoothness, rendering performance, and APK installation/update on a physical Android 10 Huawei device.

## Release rule

A release must not be published when the metadata check, unit tests, compilation, APK packaging, or release-signature verification fails. GitHub Releases retain only the three newest published releases; the fourth-oldest release and its tag are deleted after a successful publication. Each retained release contains the single canonical `app-release.apk` asset expected by the in-app updater.

Passing CI does not replace testing on physical Android devices.
