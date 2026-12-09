#!/bin/zsh
# Installs the spike on a device, copies media/ into the app's Documents, autoplays each clip
# with the scripted seek test, and pulls the diagnostics log to build/diagnostics-<device>.log.
# Usage: scripts/run-device-tests.sh <device-udid> [clip ...]
set -euo pipefail

DEVICE=$1; shift
BUNDLE=studio.gooofy.arclight.dvspike
ROOT=${0:A:h:h}
APP=$ROOT/build/dd/Build/Products/Debug-iphoneos/DVSpike.app
CLIPS=("$@")
(( $#CLIPS )) || CLIPS=(dv_p5.mkv dv_p5.mp4 dv_p8.1.mkv dv_p8.1.mp4 dv_p7_mel.mkv dv_p7_fel.mkv hdr10.mkv)
SECONDS_PER_CLIP=${SECONDS_PER_CLIP:-24}

main() {
  until_unlocked devicectl device install app --device $DEVICE $APP
  devicectl device copy to --device $DEVICE --domain-type appDataContainer --domain-identifier $BUNDLE \
    --source $ROOT/media --destination Documents --remove-existing-content true
  for clip in $CLIPS; do
    play $clip
  done
  play dv_p8.1.mkv -forceBaseLayer YES
  devicectl device copy from --device $DEVICE --domain-type appDataContainer --domain-identifier $BUNDLE \
    --source Documents/diagnostics.log --destination $ROOT/build/diagnostics-$DEVICE.log
}

play() {
  echo "▶ $*"
  until_unlocked devicectl device process launch --device $DEVICE --terminate-existing $BUNDLE -- -autoplay "$@"
  sleep $SECONDS_PER_CLIP
}

until_unlocked() {
  until "$@"; do
    echo "Waiting for the device to be unlocked…"; sleep 10
  done
}

devicectl() {
  xcrun devicectl "$@" 2>&1 | grep -vE "^\s*$" | tail -2
  return ${pipestatus[1]}
}

main
