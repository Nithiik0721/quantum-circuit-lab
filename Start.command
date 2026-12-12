#!/bin/bash
set -eu
cd "$(dirname "$0")"
build=$(mktemp -d)
trap 'rm -rf -- "$build"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -d "$build" Quantum.java Studio.java
java -cp "$build" Studio --open
