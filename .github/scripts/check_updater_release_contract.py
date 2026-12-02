#!/usr/bin/env python3
"""Fail CI when the published APK name drifts from the installed updater contract."""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path


def fail(message: str) -> int:
    print(f"::error::{message}")
    return 1


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--updater-file", required=True)
    parser.add_argument("--workflow-file", required=True)
    args = parser.parse_args()

    updater_path = Path(args.updater_file)
    workflow_path = Path(args.workflow_file)
    for path in (updater_path, workflow_path):
        if not path.is_file():
            return fail(f"Missing updater release-contract input: {path}")

    updater = updater_path.read_text(encoding="utf-8")
    workflow = workflow_path.read_text(encoding="utf-8")

    declared_name = re.search(
        r"(?m)^\s*-\s*APK file:\s*([A-Za-z0-9._-]+\.apk)\s*$",
        workflow,
    )
    uploaded_name = re.search(
        r"(?m)^\s*files:\s*native-android/app/build/outputs/apk/release/"
        r"([A-Za-z0-9._-]+\.apk)\s*$",
        workflow,
    )
    legacy_fallback = re.search(
        r'it\.optString\("name"\)\s*==\s*"([A-Za-z0-9._-]+\.apk)"',
        updater,
    )
    parses_release_metadata = bool(
        re.search(r'APK file:', updater)
        and re.search(r'optString\("body"', updater)
        and re.search(r'browser_download_url', updater)
    )

    if not declared_name:
        return fail("Build workflow does not declare one APK file in Release metadata.")
    if not uploaded_name:
        return fail("Build workflow must upload exactly one explicitly named APK asset.")
    if not legacy_fallback:
        return fail("Updater has no APK filename fallback for already-installed app versions.")
    if not parses_release_metadata:
        return fail("Updater no longer parses the APK file declared in Release metadata.")

    declared = declared_name.group(1)
    uploaded = uploaded_name.group(1)
    fallback = legacy_fallback.group(1)

    if declared != uploaded:
        return fail(
            f"Release metadata declares '{declared}', but GitHub Release uploads '{uploaded}'."
        )
    if declared != fallback:
        return fail(
            f"Published APK '{declared}' is incompatible with the installed updater fallback '{fallback}'."
        )

    print(
        "Updater/Release contract verified: "
        f"metadata='{declared}', uploaded='{uploaded}', legacy_fallback='{fallback}'."
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
