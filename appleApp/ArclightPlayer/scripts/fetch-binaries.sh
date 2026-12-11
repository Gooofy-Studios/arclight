#!/bin/zsh
# Downloads the FFmpeg and libdovi xcframeworks from the GitHub release named in binaries.version,
# verifies their checksums and unpacks them into Frameworks/. Needs the GitHub CLI, signed in.
set -euo pipefail

ROOT=${0:A:h:h}
TAG=$(<$ROOT/binaries.version)
DOWNLOAD=$(mktemp -d)

gh release download $TAG --repo Gooofy-Studios/arclight --dir $DOWNLOAD --pattern '*.zip' --pattern SHA256SUMS
(cd $DOWNLOAD && shasum -a 256 -c SHA256SUMS)
rm -rf $ROOT/Frameworks
mkdir -p $ROOT/Frameworks
for archive in $DOWNLOAD/*.zip; do
  ditto -x -k $archive $ROOT/Frameworks
done
rm -rf $DOWNLOAD
echo "Player binaries $TAG ready in Frameworks/"
