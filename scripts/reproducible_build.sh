#!/bin/bash

set -e

# Ensure executing in ...../vpn/
cd $(dirname "$0")
cd ..

IS_CONTAINER=0
if [ $(pwd) == "/build/vpn" ]; then
  IS_CONTAINER=1
fi

if [ $IS_CONTAINER -eq 0 ]; then
  # leading . to absorb env vars defined inside like CARGO_HOME
  . ./scripts/reproducible_fetch_deps.sh
fi

# Build VPN

# temporarily "disable" local.properties so java sdk and api keys are not applied to the build
if [ -f local.properties ]; then
  mv local.properties local.properties.reproducible.pause
fi

./gradlew clean

# ensure we're using the local maven repository to fetch the onionmasq artifacts while compiling tor-vpn
# clean deletes build dir so we don't issue it between steps
./gradlew assembleRelease
cp app/build/outputs/apk/release/app-*-release-unsigned.apk build
./gradlew bundleRelease
cp app/build/outputs/bundle/release/app-release.aab build

# restore local.properties if moved
if [ -f local.properties.reproducible.pause ]; then
  mv local.properties.reproducible.pause local.properties
fi

for apk in build/*.apk; do
    mv $apk $apk.unaligned
   ./bin/reproducible-apk-tools/zipalign.py --page-size 16 --pad-like-apksigner --replace $apk.unaligned $apk
   rm $apk.unaligned
 done
