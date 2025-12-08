#!/bin/bash

set -e

# Ensure executing in ...../vpn/
cd $(dirname "$0")
cd ..

ONIONMASQ_HASH=$(cat scripts/onionmasq.hash)

IS_CONTAINER=0
if [ $(pwd) == "/build/vpn" ]; then
  IS_CONTAINER=1
fi

if [ $IS_CONTAINER -eq 0 ]; then
  # leading . to absorb env vars defined inside like CARGO_HOME
  . ./scripts/reproducible_fetch_deps.sh
fi

# Get and build onionmasq
mkdir -p deps
cd deps
if [ ! -d "onionmasq" ]; then
  git clone https://gitlab.torproject.org/tpo/core/onionmasq.git
fi

cd onionmasq
git fetch
git checkout -f $ONIONMASQ_HASH

# To build onionmasq we need to set JAVA_HOME to Java 17.
# The container and the reproducible_fetch_deps.sh set the exported environment variable ONIONMASQ_JAVA_HOME
export JAVA_HOME="$ONIONMASQ_JAVA_HOME"


# Since we have overridden $CARGO_HOME and $RUSTUP_DIR we need to inject additional remaps for them
#  Find EPOCH line, add 2, append 'i' while we are at it for sed cus it's easier in the pipeline
#  Then use sed to add the remap line adding it to the existing RUSTFLAGS
LINE=$(grep -n SOURCE_DATE_EPOCH build-ndk.sh |  cut -f1 -d':' | xargs -n 1 expr 2 + | xargs printf -- '%si' | xargs echo)

if [ $IS_CONTAINER -eq 1 ]; then
  # mirroring container state so replacement lines work
  export CARGO_HOME=/root/.cargo

sed -i -e "$LINE\\
export RUSTFLAGS=\"\$RUSTFLAGS --remap-path-prefix $CARGO_HOME=/cargo/  \"" build-ndk.sh

else

sed -i -e "$LINE\\
export RUSTFLAGS=\"\$RUSTFLAGS --remap-path-prefix $CARGO_HOME=/cargo/ --remap-path-prefix $RUSTUP_HOME=/rustup/\"" build-ndk.sh

fi

cargo clean
# https://gitlab.torproject.org/tpo/core/arti/-/issues/1993
# Arti #1993: reproducible builds are not
# currently open but the current guidance is still downgrade to this version of openssl
cargo update openssl-src --precise 300.2.3+3.2.1
./build-ndk.sh
cd android/OnionmasqAndroid
./gradlew clean
./gradlew :onionmasq:build
./gradlew :onionmasq:publishLibraryReleasePublicationToMavenLocal
cd ../..

cd ../../

# Build VPN

# To build tor-vpn we need to set JAVA_HOME to Java 21.
# The container and the reproducible_fetch_deps.sh set the exported environment variable TORVPN_JAVA_HOME
export JAVA_HOME="$TORVPN_JAVA_HOME"

# temporarily "disable" local.properties so java sdk and api keys are not applied to the build
if [ -f local.properties ]; then
  mv local.properties local.properties.reproducible.pause
fi

# F-Droid contributed second line disable of remote maven repos
sed -i -e "s/gitlab.torproject.org.*'/maven.google.com'/" build.gradle

./gradlew clean

# ensure we're using the local maven repository to fetch the onionmasq artifacts while compiling tor-vpn
# clean deletes build dir so we don't issue it between steps
ENFORCE_LOCAL_MAVEN=1 ./gradlew assembleArmeabiv7aRelease
cp app/build/outputs/apk/armeabiv7a/release/app-armeabiv7a-release-unsigned.apk build
ENFORCE_LOCAL_MAVEN=1 ./gradlew assembleArm64v8aRelease
cp app/build/outputs/apk/arm64v8a/release/app-arm64v8a-release-unsigned.apk build
ENFORCE_LOCAL_MAVEN=1 ./gradlew assembleX86Release
cp app/build/outputs/apk/x86/release/app-x86-release-unsigned.apk build
ENFORCE_LOCAL_MAVEN=1 ./gradlew assembleX86_64Release
cp app/build/outputs/apk/x86_64/release/app-x86_64-release-unsigned.apk build
ENFORCE_LOCAL_MAVEN=1 ./gradlew assembleUniversalRelease
cp app/build/outputs/apk/universal/release/app-universal-release-unsigned.apk build
ENFORCE_LOCAL_MAVEN=1 ./gradlew bundleUniversalRelease
cp app/build/outputs/bundle/universalRelease/app-universal-release.aab build

# restore local.properties if moved
if [ -f local.properties.reproducible.pause ]; then
  mv local.properties.reproducible.pause local.properties
fi
# restore build.gradle after sed disabled remote repos
git checkout build.gradle



for apk in build/*.apk; do
    mv $apk $apk.unaligned
   ./bin/reproducible-apk-tools/zipalign.py --page-size 16 --pad-like-apksigner --replace $apk.unaligned $apk
   rm $apk.unaligned
 done