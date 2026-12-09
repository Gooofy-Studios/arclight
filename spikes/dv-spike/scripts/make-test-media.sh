#!/bin/zsh
# Synthesizes 30 s Dolby Vision test clips (P5, P8.1, P7 MEL, P7 FEL) plus a plain HDR10 control.
# Video: x265 10-bit PQ test pattern with a white flash at every whole second.
# Audio: 5.1 E-AC-3 with a 1 kHz beep at every whole second, so A/V offset is visible and audible.
# RPUs come from dovi_tool's generator (8.1) and its sample RPUs (5, 7 MEL, 7 FEL), repeated per frame.
# Needs: ffmpeg (with libx265), dovi_tool, mkvmerge. Output: media/
set -euo pipefail

FRAMES=720
RATE=24000/1001
ROOT=${0:A:h:h}
RPU_SAMPLES=$ROOT/vendor/dovi_tool/assets/tests
WORK=$ROOT/build/media-work
OUT=$ROOT/media
MKV_COLOUR=(--colour-matrix-coefficients 0:9 --colour-range 0:1 --colour-transfer-characteristics 0:16
  --colour-primaries 0:9 --max-content-light 0:1000 --max-frame-light 0:400
  --chromaticity-coordinates 0:0.68,0.32,0.265,0.69,0.15,0.06 --white-colour-coordinates 0:0.3127,0.329
  --max-luminance 0:1000 --min-luminance 0:0.0001)
X265_HDR="colorprim=bt2020:transfer=smpte2084:colormatrix=bt2020nc:master-display=G(13250,34500)B(7500,3000)R(34000,16000)WP(15635,16450)L(10000000,1):max-cll=1000,400:hdr10=1:repeat-headers=1"

main() {
  mkdir -p $WORK $OUT
  cd $WORK
  encode_video 1920x1080 bl.hevc
  encode_video 960x540 el.hevc
  encode_audio audio.eac3

  mkvmerge -q -o $OUT/hdr10.mkv $MKV_COLOUR bl.hevc audio.eac3

  generate_p81_rpu p81.bin
  single_layer p81.bin dv_p8.1
  repeat_sample_rpu profile5.bin p5.bin
  single_layer p5.bin dv_p5
  repeat_sample_rpu mel_orig.bin p7_mel.bin
  dual_layer p7_mel.bin dv_p7_mel
  repeat_sample_rpu fel_orig.bin p7_fel.bin
  dual_layer p7_fel.bin dv_p7_fel

  ls -la $OUT
}

encode_video() {
  local size=$1 output=$2
  ffmpeg -v error -y -f lavfi \
    -i "testsrc2=size=${size}:rate=${RATE},drawbox=color=white:t=fill:enable='lt(mod(t\,1)\,0.042)'" \
    -frames:v $FRAMES -pix_fmt yuv420p10le -c:v libx265 -preset ultrafast \
    -x265-params "${X265_HDR}:log-level=error" -f hevc $output
}

encode_audio() {
  ffmpeg -v error -y -f lavfi -i "aevalsrc='if(lt(mod(t\,1)\,0.042)\,0.5*sin(2*PI*1000*t)\,0)':s=48000" \
    -t 30.1 -ac 6 -c:a eac3 -b:a 640k $1
}

generate_p81_rpu() {
  cat > p81.json <<JSON
{ "cm_version": "V40", "profile": "8.1", "length": $FRAMES,
  "level6": { "max_display_mastering_luminance": 1000, "min_display_mastering_luminance": 1,
              "max_content_light_level": 1000, "max_frame_average_light_level": 400 } }
JSON
  dovi_tool generate -j p81.json -o $1
}

repeat_sample_rpu() {
  local sample=$1 output=$2
  local count=$(dovi_tool info -i $RPU_SAMPLES/$sample --summary | awk '/Frames/ {print $2}')
  local remove=$([[ $count -gt 1 ]] && echo "\"1-$((count - 1))\"")
  cat > edit.json <<JSON
{ "remove": [$remove], "duplicate": [{ "source": 0, "offset": 0, "length": $((FRAMES - 1)) }] }
JSON
  dovi_tool editor -i $RPU_SAMPLES/$sample -j edit.json -o $output
}

single_layer() {
  local rpu=$1 name=$2
  dovi_tool inject-rpu -i bl.hevc --rpu-in $rpu -o $name.hevc
  mkvmerge -q -o $OUT/$name.mkv $MKV_COLOUR $name.hevc audio.eac3
  ffmpeg -v error -y -i $OUT/$name.mkv -c copy -tag:v dvh1 -strict unofficial $OUT/$name.mp4
}

dual_layer() {
  local rpu=$1 name=$2
  dovi_tool inject-rpu -i el.hevc --rpu-in $rpu -o ${name}_el.hevc
  dovi_tool mux --bl bl.hevc --el ${name}_el.hevc -o $name.hevc
  mkvmerge -q -o $OUT/$name.mkv $MKV_COLOUR $name.hevc audio.eac3
}

main
