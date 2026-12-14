#!/bin/zsh
# Builds the Media3 FFmpeg audio extension (LGPL FFmpeg, audio decoders only)
# for arm64-v8a, armeabi-v7a, x86 and x86_64. Needs the Android NDK and CMake from the SDK.
# Output: libs/media3-decoder-ffmpeg.aar
set -euo pipefail

MEDIA3_TAG=1.11.1
FFMPEG_TAG=n7.1
MIN_SDK=26
NDK_VERSION=28.2.13676358
DECODERS=(aac ac3 eac3 dca truehd mlp mp3 vorbis opus flac alac pcm_mulaw pcm_alaw)

ROOT=${0:A:h:h}
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}
MEDIA3=$ROOT/vendor/media3-src
MODULE=$MEDIA3/libraries/decoder_ffmpeg/src/main
OUT=$ROOT/libs/media3-decoder-ffmpeg.aar

main() {
  fetch_sources
  build_ffmpeg
  build_aar
}

fetch_sources() {
  [[ -d $MEDIA3 ]] || git clone --depth 1 --branch $MEDIA3_TAG https://github.com/androidx/media.git $MEDIA3
  [[ -d $MODULE/jni/ffmpeg ]] || git clone --depth 1 --branch $FFMPEG_TAG https://git.ffmpeg.org/ffmpeg.git $MODULE/jni/ffmpeg
}

build_ffmpeg() {
  cd $MODULE/jni
  ./build_ffmpeg.sh $MODULE $SDK/ndk/$NDK_VERSION $(host_platform) $MIN_SDK $DECODERS
}

build_aar() {
  cd $MEDIA3
  echo "sdk.dir=$SDK" > local.properties
  ./gradlew :lib-decoder-ffmpeg:assembleRelease
  mkdir -p ${OUT:h}
  cp libraries/decoder_ffmpeg/buildout/outputs/aar/lib-decoder-ffmpeg-release.aar $OUT
  echo "Built $OUT"
}

host_platform() {
  case $(uname -s) in
    Darwin) echo darwin-x86_64 ;;
    *) echo linux-x86_64 ;;
  esac
}

main
