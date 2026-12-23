#!/bin/sh
# Makes res/raw/codec_test_*_1440.bin and codec_test_hevc_2160.bin without a GPU: ffmpeg (x264, x265, SVT-AV1),
# Python 3 and Playwright. Low delay, no reordering, 15 frames after 60 of warm-up. About 50 Mbps at 1440p120
# and 40 Mbps at 4K60. The 1080p clips come from encode.js (NVENC).
set -e
T=$(cd "$(dirname "$0")" && pwd); R=$T/../../app/src/main/res/raw
cd "$(mktemp -d)"
node "$T/render.js" 2560 1440
node "$T/render.js" 3840 2160
VF=scale=out_color_matrix=bt709:out_range=tv,format=yuv420p
hevc() {
  ffmpeg -v error -y -stream_loop 4 -framerate $3 -i f$1/%02d.png -vf $VF -c:v libx265 -preset faster -x265-params "log-level=1:bframes=0:rc-lookahead=0:keyint=60:min-keyint=60:scenecut=0:open-gop=0:ctu=32:repeat-headers=1:aud=0:info=0:bitrate=$2:vbv-maxrate=$2:vbv-bufsize=$4:colormatrix=bt709:colorprim=bt709:transfer=bt709:range=limited:frame-threads=1" out.h265
  python3 -I "$T/pack.py" hevc out.h265 "$R/codec_test_hevc_$1.bin"
}
hevc 1440 50000 120 3000
hevc 2160 40000 60 4000
ffmpeg -v error -y -stream_loop 4 -framerate 120 -i f1440/%02d.png -vf $VF -c:v libx264 -preset veryfast -tune zerolatency -profile:v high -g 60 -keyint_min 60 -b:v 50M -maxrate 50M -bufsize 3M -x264-params "scenecut=0:repeat-headers=1:sliced-threads=0:slices=1:threads=1:colormatrix=bt709:colorprim=bt709:transfer=bt709" -bsf:v filter_units=remove_types=6 out.h264
python3 -I "$T/pack.py" avc out.h264 "$R/codec_test_avc_1440.bin"
ffmpeg -v error -y -stream_loop 4 -framerate 120 -i f1440/%02d.png -vf $VF -c:v libsvtav1 -preset 8 -g 60 -b:v 50M -svtav1-params "pred-struct=1:rc=2:scd=0:lookahead=0:enable-overlays=0" -f obu out.obu
python3 -I "$T/pack.py" av1 out.obu "$R/codec_test_av1_1440.bin"
