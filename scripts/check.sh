#!/usr/bin/env bash
# Fast gate: compiles the mod and the GameTest mod, then runs the unit tests.
# Left out because it starts a game server: ./gradlew runGameTestServer
#
# Works with any JAVA_HOME that can start Gradle (17+): the toolchain in
# build.gradle picks JDK 25 for compiling and testing.
cd "$(dirname "$0")/.." || exit 1

if ./gradlew gametestClasses test --continue; then
  printf '\nAll checks passed.\n'
else
  printf '\nChecks failed.\n'
  exit 1
fi
