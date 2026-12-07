#!/usr/bin/env python3
"""Build and verify the signed Android release while keeping signing secrets step-scoped."""

from __future__ import annotations

import base64
import os
import re
import shutil
import subprocess
import tempfile
from pathlib import Path


BUNDLE_KEYS = (
    "ANDROID_KEYSTORE_BASE64",
    "ANDROID_KEYSTORE_PASSWORD",
    "ANDROID_KEY_ALIAS",
    "ANDROID_KEY_PASSWORD",
)
HEADER_PATTERN = re.compile(
    r"(?m)^[ \t]*(ANDROID_KEYSTORE_BASE64|ANDROID_KEYSTORE_PASSWORD|"
    r"ANDROID_KEY_ALIAS|ANDROID_KEY_PASSWORD)[ \t]*$"
)


def read_bundle_value(bundle: str, name: str) -> str:
    match = re.search(rf"(?m)^[ \t]*{re.escape(name)}[ \t]*$", bundle)
    if not match:
        raise ValueError(f"Signing bundle is missing {name}")

    start = match.end()
    if bundle[start:start + 2] == "\r\n":
        start += 2
    elif bundle[start:start + 1] == "\n":
        start += 1

    following = HEADER_PATTERN.search(bundle, start)
    end = following.start() if following else len(bundle)
    value = bundle[start:end].strip()
    if not value:
        raise ValueError(f"Signing bundle has an empty {name}")
    if name != "ANDROID_KEYSTORE_BASE64" and ("\n" in value or "\r" in value):
        raise ValueError(f"Signing bundle has an invalid multiline value for {name}")
    return value


def run_capture(command: list[str], env: dict[str, str], label: str) -> str:
    result = subprocess.run(
        command,
        check=False,
        text=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        env=env,
    )
    if result.returncode != 0:
        raise RuntimeError(f"{label} failed (exit code {result.returncode})")
    return result.stdout + result.stderr


def main() -> int:
    bundle = os.environ.get("MOBIN_APPS_SIGNING_BUNDLE", "")
    if not bundle.strip():
        raise SystemExit("Missing MOBIN_APPS_SIGNING_BUNDLE repository secret")

    try:
        values = {name: read_bundle_value(bundle, name) for name in BUNDLE_KEYS}
        encoded_keystore = re.sub(r"\s+", "", values["ANDROID_KEYSTORE_BASE64"])
        keystore_bytes = base64.b64decode(encoded_keystore, validate=True)
        if not keystore_bytes:
            raise ValueError("Decoded signing keystore is empty")
    except (ValueError, base64.binascii.Error) as error:
        raise SystemExit(f"Invalid Mobin Apps signing bundle: {error}") from None

    # Mask parsed passwords too; GitHub only automatically masks the original bundle.
    for secret_name in ("ANDROID_KEYSTORE_PASSWORD", "ANDROID_KEY_PASSWORD"):
        print(f"::add-mask::{values[secret_name]}", flush=True)

    expected_version_code = os.environ.get("EXPECTED_VERSION_CODE", "").strip()
    expected_version_name = os.environ.get("EXPECTED_VERSION_NAME", "").strip()
    if not expected_version_code.isdigit() or not expected_version_name:
        raise SystemExit("Expected Android version metadata was not provided")

    android_home = Path(
        os.environ.get("ANDROID_HOME")
        or os.environ.get("ANDROID_SDK_ROOT")
        or "/usr/local/lib/android/sdk"
    )
    build_tools = android_home / "build-tools" / "35.0.0"
    apk = Path("native-android/app/build/outputs/apk/release/app-release.apk")

    temp_root = Path(tempfile.mkdtemp(prefix="qandil-signing-", dir=os.environ.get("RUNNER_TEMP")))
    keystore_path = temp_root / "mobin-apps-release.jks"

    try:
        keystore_path.write_bytes(keystore_bytes)
        keystore_path.chmod(0o600)

        # Remove the original packed secret from child processes. Only Gradle and
        # the local signature-verification commands receive the individual values.
        os.environ.pop("MOBIN_APPS_SIGNING_BUNDLE", None)
        build_env = os.environ.copy()
        build_env.update(
            {
                "ANDROID_KEYSTORE_PATH": str(keystore_path),
                "ANDROID_KEYSTORE_PASSWORD": values["ANDROID_KEYSTORE_PASSWORD"],
                "ANDROID_KEY_ALIAS": values["ANDROID_KEY_ALIAS"],
                "ANDROID_KEY_PASSWORD": values["ANDROID_KEY_PASSWORD"],
            }
        )

        subprocess.run(
            ["gradle", "-p", "native-android", "--no-daemon", ":app:assembleRelease"],
            check=True,
            env=build_env,
        )

        if not apk.is_file() or apk.stat().st_size == 0:
            raise RuntimeError("Gradle completed without producing the release APK")

        apksigner = build_tools / "apksigner"
        aapt = build_tools / "aapt"
        verification = run_capture(
            [
                str(apksigner),
                "verify",
                "--verbose",
                "--print-certs",
                "--min-sdk-version",
                "23",
                str(apk),
            ],
            build_env,
            "APK signature verification",
        )
        for signature in (
            "Verified using v1 scheme (JAR signing): true",
            "Verified using v2 scheme (APK Signature Scheme v2): true",
            "Verified using v3 scheme (APK Signature Scheme v3): true",
        ):
            if signature not in verification:
                raise RuntimeError(f"APK is missing a required signature: {signature}")

        key_info = run_capture(
            [
                "keytool",
                "-list",
                "-v",
                "-keystore",
                str(keystore_path),
                "-storepass:env",
                "ANDROID_KEYSTORE_PASSWORD",
                "-alias",
                values["ANDROID_KEY_ALIAS"],
            ],
            build_env,
            "Signing certificate verification",
        )
        key_sha1_match = re.search(r"(?m)^\s*SHA1:\s*([0-9A-Fa-f:]+)\s*$", key_info)
        apk_sha1_match = re.search(
            r"(?m)^Signer #1 certificate SHA-1 digest:\s*([0-9A-Fa-f:]+)\s*$",
            verification,
        )
        if not key_sha1_match or not apk_sha1_match:
            raise RuntimeError("Could not read the signing certificate fingerprint")
        key_sha1 = key_sha1_match.group(1).replace(":", "").upper()
        apk_sha1 = apk_sha1_match.group(1).replace(":", "").upper()
        if not key_sha1 or apk_sha1 != key_sha1:
            raise RuntimeError("APK signing certificate does not match the permanent Mobin Apps key")

        badging = run_capture([str(aapt), "dump", "badging", str(apk)], build_env, "APK metadata verification")
        expected_package = (
            f"package: name='com.example.weather' versionCode='{expected_version_code}' "
            f"versionName='{expected_version_name}'"
        )
        if expected_package not in badging:
            raise RuntimeError("APK package name or version does not match Gradle release metadata")
        if "sdkVersion:'26'" not in badging:
            raise RuntimeError("APK minimum Android version is not API 26")

        print("Signed APK identity, Mobin Apps certificate, and V1/V2/V3 signatures verified.")
        print(f"Certificate SHA-1: {key_sha1}")
        print(f"APK metadata verified: {expected_version_name} (versionCode {expected_version_code}).")
        return 0
    finally:
        shutil.rmtree(temp_root, ignore_errors=True)


if __name__ == "__main__":
    raise SystemExit(main())
