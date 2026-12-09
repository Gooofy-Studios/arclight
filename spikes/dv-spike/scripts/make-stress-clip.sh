#!/bin/zsh
# Turns a long high-quality source (e.g. a ProRes trailer) into a UHD-remux-like stress clip:
# 4K HEVC Main10 at ~90 Mbps (hardware encoder), SDR mapped to HDR10/PQ, DV P8.1 RPU, 5.1 E-AC-3, MKV.
# Usage: scripts/make-stress-clip.sh <source> <name>   Output: media/stress/<name>.mkv
set -euo pipefail

SOURCE=$1
NAME=$2
BITRATE=90M
ROOT=${0:A:h:h}
WORK=$ROOT/build/stress-work
OUT=$ROOT/media/stress

main() {
  mkdir -p $WORK $OUT
  cd $WORK
  python3 -I $ROOT/scripts/sdr-to-pq-lut.py sdr_to_pq.cube
  encode_video bl.hevc
  ffmpeg -v error -y -i $SOURCE -map 0:a:0 -c:a eac3 -b:a 640k -ac 6 audio.eac3
  generate_rpu $(count_frames bl.hevc) rpu.bin
  dovi_tool inject-rpu -i bl.hevc --rpu-in rpu.bin -o dv.hevc
  mkvmerge -q -o $OUT/$NAME.mkv $(hdr10_colour_flags) --default-duration 0:24p dv.hevc audio.eac3
  rm -f bl.hevc dv.hevc
  ls -la $OUT/$NAME.mkv
}

encode_video() {
  ffmpeg -v error -stats -y -i $SOURCE -map 0:v:0 \
    -vf "scale=3840:-2:in_color_matrix=bt709,format=rgb48le,lut3d=sdr_to_pq.cube,scale=out_color_matrix=bt2020:out_range=tv,format=p010le" \
    -c:v hevc_videotoolbox -profile:v main10 -b:v $BITRATE -maxrate $BITRATE -g 48 -tag:v hvc1 \
    -color_primaries bt2020 -color_trc smpte2084 -colorspace bt2020nc -color_range tv \
    -bsf:v hevc_metadata=colour_primaries=9:transfer_characteristics=16:matrix_coefficients=9:video_full_range_flag=0 \
    -f hevc $1
}

count_frames() {
  ffprobe -v error -count_packets -select_streams v:0 -show_entries stream=nb_read_packets -of csv=p=0 $1
}

generate_rpu() {
  cat > rpu.json <<JSON
{ "cm_version": "V40", "profile": "8.1", "length": $1,
  "level6": { "max_display_mastering_luminance": 1000, "min_display_mastering_luminance": 1,
              "max_content_light_level": 1000, "max_frame_average_light_level": 203 } }
JSON
  dovi_tool generate -j rpu.json -o $2
}

hdr10_colour_flags() {
  echo --colour-matrix-coefficients 0:9 --colour-range 0:1 --colour-transfer-characteristics 0:16 \
    --colour-primaries 0:9 --max-content-light 0:1000 --max-frame-light 0:203 \
    --chromaticity-coordinates 0:0.68,0.32,0.265,0.69,0.15,0.06 --white-colour-coordinates 0:0.3127,0.329 \
    --max-luminance 0:1000 --min-luminance 0:0.0001
}

main
