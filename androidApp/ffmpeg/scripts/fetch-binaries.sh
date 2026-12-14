#!/usr/bin/env bash
# Downloads the Media3 FFmpeg extension AAR from the GitHub release named in binaries.version,
# verifies its checksum and puts it in libs/. Needs the GitHub CLI, signed in.
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/.." && pwd)
TAG=$(<"$ROOT/binaries.version")
DOWNLOAD=$(mktemp -d)

gh release download "$TAG" --repo Gooofy-Studios/arclight --dir "$DOWNLOAD" --pattern '*.aar' --pattern SHA256SUMS
(cd "$DOWNLOAD" && shasum -a 256 -c SHA256SUMS)
mkdir -p "$ROOT/libs"
mv "$DOWNLOAD"/*.aar "$ROOT/libs/"
rm -rf "$DOWNLOAD"
echo "FFmpeg extension $TAG ready in libs/"
