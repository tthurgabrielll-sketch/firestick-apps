#!/usr/bin/env bash
set -euo pipefail
umask 077
export PATH="$ANDROID_HOME/build-tools/35.0.0:$PATH"
PIN=1e16867af0af2586b8c405778ec04e6bdd8faa54ba0fc33c864bfe5a7c7dd4fd
[[ "$BUILD" =~ ^[0-9]+$ ]]
case "$BRANCH" in
  a-cabo|a-cabo-2) pkg=com.acabo.tv; app=A-Cabo; workflow=a-cabo; key=cabo; manifest=apk/version.json ;;
  seeyou-web-tv-v1) pkg=br.com.seeyou.webtv; app=SeeYou; workflow=seeyou-web-tv; key=seeyou; manifest=tv-update.json ;;
  seeyou-ao-vivo) pkg=br.com.seeyou.aovivo; app=SeeYou-Ao-Vivo; workflow=seeyou-web-tv; key=seeyou-live; manifest=tv-update.json ;;
  youtube-central-tv) pkg=org.smarttube.stable; app=YouTube; workflow=youtube; key=youtube; manifest=tv-update.json ;;
  internet-fire-tv) pkg=com.firetv.internet; app=Internet; workflow=internet-fire-tv; key=internet; manifest=tv-update.json ;;
  *) exit 1 ;;
esac
mkdir -p "$RUNNER_TEMP/central"
cd "$RUNNER_TEMP/central"
api(){ gh api "repos/$GITHUB_REPOSITORY/$1"; }
head_sha(){ api "git/ref/heads/$1" | jq -er .object.sha; }
raw(){ curl --fail --silent --show-error --retry 3 -H "Authorization: Bearer $GH_TOKEN" -H 'Accept: application/vnd.github.raw+json' "https://api.github.com/repos/$GITHUB_REPOSITORY/contents/$1?ref=$2"; }
inspect(){
  aapt2 dump badging "$1" > info
  grep -Fq "package: name='$pkg' versionCode='" info
  if grep -q '^application-debuggable' info; then exit 1; fi
  sed -n "s/^package: .*versionCode='\([0-9]*\)'.*/\1/p" info
}
verify(){
  apksigner verify --print-certs "$1" > cert
  test "$(awk '/^Signer #[0-9]+ certificate SHA-256 digest:/ {print $NF}' cert)" = "$PIN"
}
case "$1" in
preparar)
  api "actions/runs/$BUILD" > run.json
  jq -e --arg b "$BRANCH" --arg p ".github/workflows/$workflow.yml" --arg repo "$GITHUB_REPOSITORY" '
    .head_branch==$b and .head_repository.full_name==$repo and .path==$p and
    (.event=="push" or .event=="workflow_dispatch") and .conclusion=="success"' run.json
  head_sha "$BRANCH" > head
  test "$(jq -r .head_sha run.json)" = "$(cat head)"
  raw "$manifest" "$(cat head)" > old.json
  if [[ "$key" == youtube ]]; then
    gh run download "$BUILD" -R "$GITHUB_REPOSITORY" -n youtube-before-signing -D variants
    mapfile -t files < <(find variants -type f -name '*_universal.apk')
    test "${#files[@]}" = 1
    zipalign -f -p 4 "${files[0]}" aligned.apk
  else
    ref=$(head_sha "build-$key-$BUILD")
    test "$(api "git/commits/$ref" | jq -r .parents[0].sha)" = "$(cat head)"
    raw aligned.apk "$ref" > aligned.apk
  fi
  zipalign -c -p 4 aligned.apk
  code=$(inspect aligned.apk)
  [[ "$code" =~ ^[1-9][0-9]*$ ]]
  old=$(jq -er '.code | numbers' old.json)
  if (( code <= old )); then echo "Sem versão superior a $old"; exit 0; fi
  echo "$code" > code
  raw nova.cms a1adf5814448abee9c30b3c1d85493afeb717b92 > backup.cms
  test "$(git hash-object backup.cms)" = 5d3a9474fd857bb766c89c25fc7ca6be4a2eb7cc
  echo READY=yes >> "$GITHUB_ENV"
  ;;
assinar)
  : "${RECOVERY:?Configure CENTRAL_RECOVERY_PEM no ambiente central-firetv}"
  private=$(mktemp -d)
  trap 'rm -rf "$private"' EXIT
  printf '%s\n' "$RECOVERY" > "$private/key"
  unset RECOVERY
  openssl cms -decrypt -binary -inform PEM -in backup.cms -inkey "$private/key" |
    tar -xf - -C "$private" firetv.p12 pass.txt
  apksigner sign --ks "$private/firetv.p12" --ks-key-alias firetv --ks-pass "file:$private/pass.txt" --out signed.apk aligned.apk
  verify signed.apk
  ;;
publicar)
  verify signed.apk
  code=$(cat code)
  test "$(inspect signed.apk)" = "$code"
  test "$(head_sha "$BRANCH")" = "$(cat head)"
  hash=$(sha256sum signed.apk | cut -d' ' -f1)
  git init -q -b "$BRANCH" publish
  cd publish
  git remote add origin "https://github.com/$GITHUB_REPOSITORY.git"
  gh auth setup-git
  git fetch -q --depth=1 origin "$BRANCH"
  test "$(git rev-parse FETCH_HEAD)" = "$(cat ../head)"
  git reset --mixed FETCH_HEAD >/dev/null
  if [[ "$key" == cabo ]]; then
    mkdir apk
    cp ../signed.apk apk/A-Cabo.apk
    git add -f apk/A-Cabo.apk
    jq -n --argjson code "$code" --arg sha256 "$hash" '{code:$code,sha256:$sha256}' > "$manifest"
  else
    tag="central-$key-$code"
    file="$app-$code.apk"
    cp ../signed.apk "$file"
    export GH_REPO="$GITHUB_REPOSITORY"
    if ! gh release view "$tag" >/dev/null 2>&1; then
      gh release create "$tag" "$file" --target "$(cat ../head)" --title "$app • $code" --notes "Atualização assinada da Central Fire TV" --latest=false
    fi
    gh release download "$tag" -p "$file" -D check
    cmp "$file" "check/$file"
    jq -n --argjson code "$code" --arg sha256 "$hash" --arg asset "$tag/$file" '{code:$code,sha256:$sha256,asset:$asset}' > "$manifest"
  fi
  git add -f "$manifest"
  git -c user.name=github-actions -c user.email='41898282+github-actions[bot]@users.noreply.github.com' commit -qm "Central • $app $code verificado"
  git push origin "HEAD:refs/heads/$BRANCH"
  ;;
*) exit 1 ;;
esac
