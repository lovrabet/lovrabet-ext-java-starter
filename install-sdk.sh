#!/usr/bin/env bash
set -euo pipefail

ZIP_PATH="${1:-lovrabet-ext-sdk-bundle.zip}"
if [[ ! -f "$ZIP_PATH" ]]; then
  echo "Usage: ./install-sdk.sh <path-to-lovrabet-ext-sdk-bundle.zip>"
  echo "Download lovrabet-ext-sdk-bundle.zip from GitHub Releases first."
  exit 1
fi

TARGET_DIR="$HOME/.m2/repository/com/lovrabet/runtime"
mkdir -p "$TARGET_DIR"
unzip -o "$ZIP_PATH" -d "$TARGET_DIR"
echo "Installed lovrabet-ext-sdk bundle to $TARGET_DIR"
