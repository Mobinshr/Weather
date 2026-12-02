#!/usr/bin/env python3
"""Validate the Android version metadata used to build and publish the APK."""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument(
        "--gradle-file",
        required=True,
        help="Gradle file containing android.defaultConfig versionName/versionCode",
    )
    args = parser.parse_args()

    gradle_path = Path(args.gradle_file)
    if not gradle_path.is_file():
        print(f"::error::Missing Gradle metadata file: {gradle_path}")
        return 1

    gradle_text = gradle_path.read_text(encoding="utf-8")
    name_match = re.search(r"""\bversionName\s*(?:=)?\s*["']([^"']+)["']""", gradle_text)
    code_match = re.search(r"""\bversionCode\s*(?:=)?\s*(\d+)""", gradle_text)
    if not name_match or not code_match:
        print(f"::error::Could not read versionName/versionCode from {gradle_path}")
        return 1

    version_name = name_match.group(1)
    version_code = code_match.group(1)
    if int(version_code) < 1:
        print("::error::versionCode must be a positive integer")
        return 1

    print(f"Android release metadata verified: {version_name} (versionCode {version_code}).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
