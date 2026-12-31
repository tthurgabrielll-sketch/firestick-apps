#!/usr/bin/env bash
set -euo pipefail
export REGRESSION_MEDIA="$(mktemp -d)"
trap 'rm -rf "$REGRESSION_MEDIA"' EXIT
ffmpeg -hide_banner -loglevel error -y -f lavfi -i color=c=red:s=480x270:r=10:d=3 -c:v libvpx -b:v 100k -an "$REGRESSION_MEDIA/preview.webm"
ffmpeg -hide_banner -loglevel error -y -f lavfi -i color=c=navy:s=640x360:r=10:d=20 -c:v libvpx -b:v 100k -an "$REGRESSION_MEDIA/movie.webm"
for suite in check.py extra.py review3.py review3-final.py episodes-guide.py direct-live.py; do python3 "$(dirname "$0")/$suite"; done
