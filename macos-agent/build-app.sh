#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

echo "Building PixelDeckAgent (release)..."
swift build -c release

APP_DIR="$SCRIPT_DIR/PixelDeckAgent.app"
rm -rf "$APP_DIR"
mkdir -p "$APP_DIR/Contents/MacOS" "$APP_DIR/Contents/Resources"

cp "$SCRIPT_DIR/.build/release/PixelDeckAgent" "$APP_DIR/Contents/MacOS/PixelDeckAgent"
cp "$SCRIPT_DIR/Info.plist" "$APP_DIR/Contents/Info.plist"

# Ad-hoc codesign so macOS Accessibility & Local Network permissions persist cleanly
codesign --force --deep --sign - "$APP_DIR" 2>/dev/null || true

echo "Built $APP_DIR successfully."
echo "Run with: open \"$APP_DIR\""
