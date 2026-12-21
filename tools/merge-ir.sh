#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
cache=${REMOTE_CACHE:-.cache}
export PATH="$JAVA_HOME/bin:$PATH"
std=$cache/kotlin-stdlib-2.0.21.jar
mkdir -p ir licenses docs build
java -cp "$cache/kotlin/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -language-version 2.0 -jvm-target 1.8 -classpath "$std" src/main/kotlin/com/tapremote/android/Infrared.kt tools/MergeIr.kt -d build/merge.jar
java -cp "build/merge.jar:$std" com.tapremote.android.MergeIrKt "$1" "$2" "${3:-build/brands/full.zip}"
