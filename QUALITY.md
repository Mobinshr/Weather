# Quality Assurance Standard

This repository follows the Mobin Apps QA baseline.

## Automated checks

The **Quality Gate** workflow runs for pull requests targeting `main`, every push to `main`, and manual dispatch. The check is named **Quality Gate / quality**.

- Verify that the current application version and version code in Gradle match the release metadata in `README.md`.
- Run the project's automated test suite.
- Compile the app and build a debug APK without using release-signing secrets.
- The release workflow independently runs its release build, APK identity checks, and permanent signing-certificate verification before publishing.

## Project-specific automated commands

- `npm run build:core`
- `npm run test:core`
- `npm run test:city-search`
- `npm run test:runtime`
- `gradle -p native-android :app:testDebugUnitTest`
- `gradle -p native-android :app:assembleDebug`

## Manual device checks still required

These checks cannot be fully simulated by GitHub-hosted CI:

- GPS، جست‌وجوی فارسی/انگلیسی و جابه‌جایی بین شهرها
- تازه‌سازی پنج‌دقیقه‌ای هنگام بازبودن برنامه و کش آفلاین
- اعلان بارش، مجوز اعلان، اجرای پس‌زمینه و رفتار WorkManager در محدودیت باتری

## Release rule

A release must not be published when the metadata check, unit tests, compilation, APK packaging, or release-signature verification fails. Passing CI does not replace testing on physical Android devices.
