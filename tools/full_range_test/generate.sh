#!/bin/sh
# Regenerates app/src/main/res/raw/full_range_test_{avc,hevc}.mp4: the clips the
# "full range" visual test plays through MediaCodec. Both are encoded and flagged
# as FULL range (VUI video_full_range_flag=1), like a full-range stream.
#   Top row:    black background (Y=0),   bars Y = 46 36 26 16 11 6
#   Bottom row: white background (Y=255), bars Y = 205 215 225 237 243 249
# Bars 4-6 of each row only exist in full range: a device that treats the video
# as limited range crushes them into the background. The app asks about the white
# row (always visible when range is right); the black row is only a reference.
set -e
cd "$(dirname "$0")"
OUT=../../app/src/main/res/raw
python3 pattern.py
P="-color_range pc -colorspace bt709 -color_primaries bt709 -color_trc bt709"
IN="-f rawvideo -pix_fmt yuv420p -color_range pc -s 768x432 -r 10 -i pattern.yuv -frames:v 10"
ffmpeg -y -loglevel error $IN -c:v libx264 -profile:v high -level 3.1 -pix_fmt yuv420p -qp 2 -g 10 -bf 0 $P \
  -x264-params fullrange=on:colorprim=bt709:transfer=bt709:colormatrix=bt709 -movflags +faststart -an $OUT/full_range_test_avc.mp4
ffmpeg -y -loglevel error $IN -c:v libx265 -tag:v hvc1 -pix_fmt yuv420p $P \
  -x265-params log-level=error:profile=main:qp=8:keyint=10:min-keyint=10:bframes=0:open-gop=0:range=full:colorprim=bt709:transfer=bt709:colormatrix=bt709 \
  -movflags +faststart -an $OUT/full_range_test_hevc.mp4
rm -f pattern.yuv
