#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -d "$tmp" app/src/main/java/com/mike/mylivetv/Stream.java app/src/main/java/com/mike/mylivetv/Playlist.java tests/ParserTest.java
java -cp "$tmp" com.mike.mylivetv.ParserTest
