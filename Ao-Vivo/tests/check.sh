#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d ./test.XXXXXX)
trap 'rm -rf "$tmp"' EXIT
src=app/src/main/java/br/navegador
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -encoding UTF-8 -d "$tmp" "$src/Rules.java" "$src/UpdatePolicy.java" tests/RulesTest.java
java -Xmx64m -cp "$tmp" br.navegador.RulesTest
node --check app/src/main/assets/protecao.js

