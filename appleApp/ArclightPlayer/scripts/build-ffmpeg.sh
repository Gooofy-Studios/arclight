#!/bin/zsh
# Builds LGPL FFmpeg (demuxers, audio decoders and image subtitle decoders) as dynamic xcframeworks
# (libavutil, libswresample, libavcodec, libavformat)
# for iOS device and simulator. Output: Frameworks/<lib>.xcframework
set -euo pipefail

FFMPEG_TAG=n7.1
MIN_IOS=17.0
LIBS=(libavutil libswresample libavcodec libavformat)

ROOT=${0:A:h:h}
SRC=$ROOT/vendor/ffmpeg-src
WORK=$ROOT/build/ffmpeg-work
OUT=$ROOT/Frameworks

main() {
  fetch_source
  build_slice iphoneos arm64-apple-ios$MIN_IOS
  build_slice iphonesimulator arm64-apple-ios$MIN_IOS-simulator
  for lib in $LIBS; do
    make_xcframework $lib
  done
}

fetch_source() {
  [[ -d $SRC ]] || git clone --depth 1 --branch $FFMPEG_TAG https://git.ffmpeg.org/ffmpeg.git $SRC
}

build_slice() {
  local sdk=$1 target=$2
  local build=$WORK/$sdk prefix=$WORK/$sdk/install
  local sysroot=$(xcrun --sdk $sdk --show-sdk-path)
  local cc="$(xcrun --sdk $sdk -f clang) -target $target -isysroot $sysroot"

  rm -rf $build && mkdir -p $build && cd $build
  $SRC/configure \
    --prefix=$prefix \
    --enable-cross-compile --target-os=darwin --arch=aarch64 \
    --cc="$cc" --as="$cc" \
    --extra-ldflags="-Wl,-headerpad_max_install_names" \
    --install-name-dir='@rpath' \
    --enable-shared --disable-static --enable-pic \
    --disable-programs --disable-doc --disable-stripping \
    --disable-everything \
    --disable-avdevice --disable-avfilter --disable-swscale \
    --disable-network --disable-iconv --disable-bzlib --disable-lzma \
    --disable-videotoolbox --disable-audiotoolbox \
    --enable-protocol=file \
    --enable-demuxer=matroska,mov,mpegts,avi \
    --enable-parser=h264,hevc,ac3,aac,opus,dca,mlp,flac,mpegaudio,vorbis \
    --enable-decoder=ac3,eac3,aac,opus,dca,truehd,mlp,flac,mp3float,vorbis \
    --enable-decoder=pcm_s16le,pcm_s16be,pcm_s24le,pcm_s32le,pcm_f32le \
    --enable-decoder=pgssub,dvdsub
  make -j$(sysctl -n hw.ncpu)
  make install
}

make_xcframework() {
  local lib=$1
  local args=()
  for sdk in iphoneos iphonesimulator; do
    local fw=$(wrap_framework $lib $sdk)
    args+=(-framework $fw -debug-symbols $(extract_dsym $fw))
  done
  rm -rf $OUT/$lib.xcframework
  mkdir -p $OUT
  xcodebuild -create-xcframework $args -output $OUT/$lib.xcframework
}

wrap_framework() {
  local lib=$1 sdk=$2
  local prefix=$WORK/$sdk/install
  local fw=$WORK/$sdk/frameworks/$lib.framework
  local dylib=$(readlink -f $prefix/lib/$lib.dylib)

  rm -rf $fw && mkdir -p $fw/Headers
  cp $dylib $fw/$lib
  install_name_tool -id @rpath/$lib.framework/$lib $fw/$lib
  for dep in $LIBS; do
    local old=$(otool -L $fw/$lib | awk -v d="@rpath/$dep" 'index($1, d) == 1 {print $1}')
    [[ -n $old && $dep != $lib ]] && install_name_tool -change $old @rpath/$dep.framework/$dep $fw/$lib
  done
  cp -R $prefix/include/$lib/. $fw/Headers/
  write_info_plist $lib $sdk > $fw/Info.plist
  cp $ROOT/scripts/FFmpegPrivacyInfo.xcprivacy $fw/PrivacyInfo.xcprivacy
  echo $fw
}

extract_dsym() {
  local fw=$1
  local lib=${fw:t:r}
  local dsym=${fw:h}/$lib.framework.dSYM
  rm -rf $dsym
  dsymutil $fw/$lib -o $dsym >&2
  strip -S -x $fw/$lib
  echo $dsym
}

write_info_plist() {
  local lib=$1 sdk=$2
  local platform=$([[ $sdk == iphoneos ]] && echo iPhoneOS || echo iPhoneSimulator)
  cat <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>CFBundleExecutable</key><string>$lib</string>
  <key>CFBundleIdentifier</key><string>org.ffmpeg.$lib</string>
  <key>CFBundleName</key><string>$lib</string>
  <key>CFBundlePackageType</key><string>FMWK</string>
  <key>CFBundleShortVersionString</key><string>${FFMPEG_TAG#n}</string>
  <key>CFBundleVersion</key><string>1</string>
  <key>CFBundleSupportedPlatforms</key><array><string>$platform</string></array>
  <key>MinimumOSVersion</key><string>$MIN_IOS</string>
</dict>
</plist>
PLIST
}

main
