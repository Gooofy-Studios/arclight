#!/bin/zsh
# Zips the xcframeworks in Frameworks/ into dist/ with a SHA256SUMS file, ready for a GitHub release.
set -euo pipefail

ROOT=${0:A:h:h}
DIST=$ROOT/dist

rm -rf $DIST
mkdir -p $DIST
cd $ROOT/Frameworks
for framework in *.xcframework; do
  ditto -c -k --keepParent $framework $DIST/$framework.zip
done
cd $DIST
shasum -a 256 *.zip > SHA256SUMS
cat SHA256SUMS
