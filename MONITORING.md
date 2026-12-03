# Diagnostics and crash reports

Qandil Weather does not include remote crash or performance telemetry.

- The Sentry Android SDK and DSN integration have been removed.
- The app does not display a remote-diagnostics consent prompt or send diagnostics to a third-party service.
- Crash reports remain local on the device. If the app closes unexpectedly, Qandil can display the saved report on the next launch so the user can copy it and share it manually.

Automated tests and Android 10 startup smoke tests remain part of CI. Real-device checks are still required for final compatibility validation.
