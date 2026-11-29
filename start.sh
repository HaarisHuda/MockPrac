#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
if ! command -v javac >/dev/null 2>&1; then
  echo "Install JDK 17 or newer and make java and javac available on PATH."
  exit 1
fi
mkdir -p build
javac -encoding UTF-8 -sourcepath src -d build src/PracticeServer.java
java -cp build PracticeServer "$@"
