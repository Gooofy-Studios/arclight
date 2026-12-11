#!/bin/zsh
# Builds dovi_tool's libdovi (MIT) as a static xcframework for iOS device and simulator.
# Needs rustup and cargo-c. Output: Frameworks/libdovi.xcframework
set -euo pipefail

ROOT=${0:A:h:h}
SRC=$ROOT/vendor/dovi_tool/dolby_vision
WORK=$ROOT/build/libdovi-work
OUT=$ROOT/Frameworks/libdovi.xcframework
TARGETS=(aarch64-apple-ios aarch64-apple-ios-sim)

main() {
  [[ -d $SRC ]] || git clone --depth 1 https://github.com/quietvoid/dovi_tool.git $ROOT/vendor/dovi_tool
  rustup target add $TARGETS
  local args=()
  for target in $TARGETS; do
    build_target $target
    args+=(-library $WORK/$target/lib/libdovi.a -headers $WORK/$target/include)
  done
  rm -rf $OUT
  xcodebuild -create-xcframework $args -output $OUT
}

build_target() {
  local target=$1
  cd $SRC
  IPHONEOS_DEPLOYMENT_TARGET=17.0 cargo cinstall --release --library-type staticlib \
    --target $target --prefix / --destdir $WORK/$target
}

main
