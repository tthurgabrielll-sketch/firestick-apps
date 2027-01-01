#!/usr/bin/env bash
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
export REGRESSION_MEDIA="${REGRESSION_MEDIA:-$here/fixtures}"
test -s "$REGRESSION_MEDIA/preview.webm"
test -s "$REGRESSION_MEDIA/movie.webm"
mkdir -p /tmp/seeyou-tests
javac -d /tmp/seeyou-tests "$here/../../app/src/main/java/br/com/seeyou/webtv/GuideState.java" "$here/../GuideStateTest.java"
java -cp /tmp/seeyou-tests br.com.seeyou.webtv.GuideStateTest
node "$here/taps.cjs"
python3 "$here/native-guide.py"
for suite in check.py extra.py review3.py review3-final.py episodes-guide.py direct-live.py firetv-fast-guide.py rapid.py; do python3 "$here/$suite"; done
