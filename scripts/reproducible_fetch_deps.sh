#!/bin/bash

set -e

# Ensure executing in ...../vpn/
cd $(dirname "$0")
cd ..

echo "Fetching Environment..."

UNZIP=$(whereis unzip | wc | awk '{print $2}')
if [ $UNZIP -eq 1 ]; then
  echo "Error: unzip may be required, please install"
  exit 1
fi

CURL=$(whereis curl | wc | awk '{print $2}')
if [ $CURL -eq 1 ]; then
  echo "Error: curl may be required, please install"
  exit 1
fi

# tor-vpn requires Java 21
if [ -d /usr/lib/jvm/java-21-openjdk-amd64 ]; then
  echo "  System Java 21 found, using!"
  export PATH="/usr/lib/jvm/java-21-openjdk-amd64/bin/":$PATH

  export ONIONMASQ_JAVA_HOME="/usr/lib/jvm/java-21-openjdk-amd64/"
  export TORVPN_JAVA_HOME="/usr/lib/jvm/java-21-openjdk-amd64/"
else
  if [ ! -d "bin/openlogic-openjdk-21.0.8+9-linux-x64/bin/" ]; then
    echo "  System Java 21 not found, stop script and `apt install` if you'd prefer to use now, else will download 3rd party JDK..."
    sleep 3
    echo "  Java 21 not found, attempting to download..."
    mkdir -p bin
    cd bin
    curl https://builds.openlogic.com/downloadJDK/openlogic-openjdk/21.0.8+9/openlogic-openjdk-21.0.8+9-linux-x64.tar.gz -o openjdk-21.0.8+9-linux-x64.tar.gz
    tar -xzf openjdk-21.0.8+9-linux-x64.tar.gz
    rm openjdk-21.0.8+9-linux-x64.tar.gz
    cd ..
  fi
  export PATH="$PWD/bin/openlogic-openjdk-21.0.8+9-linux-x64/bin/":$PATH
  export ONIONMASQ_JAVA_HOME="$PWD/bin/openlogic-openjdk-21.0.8+9-linux-x64"
  export TORVPN_JAVA_HOME="$PWD/bin/openlogic-openjdk-21.0.8+9-linux-x64"
fi

echo "  Java 21 OK!"

# set a default
export JAVA_HOME="$TORVPN_JAVA_HOME"


export RUSTUP_HOME=$PWD/bin/rustup
export CARGO_HOME=$PWD/bin/cargo

if [ ! -d $RUSTUP_HOME ]; then

  echo "  rustup not installed, fetching..."
  echo ""

  mkdir -p bin
  curl --proto '=https' --tlsv1.2 -sSf https://sh.rustup.rs -o bin/rustup-init.sh
  chmod a+x bin/rustup-init.sh
  ./bin/rustup-init.sh -y
fi

. "$CARGO_HOME/env"

MSRV=$(cat scripts/msrv.txt)
RUST_VER=$(rustup default  | cut -b 1-6)
if [ "$RUST_VER" != $MSRV ] ; then
  echo "  Rust $MSRV: not found. Installing..."
  echo ""
  rustup default  $MSRV
  rustup target add aarch64-linux-android armv7-linux-androideabi i686-linux-android x86_64-linux-android
fi

echo "  Rust $MSRV OK!"

if [ ! -d bin/Android/Sdk ]; then
  echo "  Android SDK not found. Installing..."
  echo ""
  mkdir -p bin/Android/Sdk/cmdline-tools
  pushd bin/Android/Sdk/cmdline-tools
  curl https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip -o commandlinetools-linux-13114758_latest.zip
  # todo: if no unzip, fails, and further runs thinks the ndk is installed
  unzip -qq commandlinetools-linux-13114758_latest.zip
  mv cmdline-tools latest
  cd latest/bin
  yes | ./sdkmanager --licenses
  ./sdkmanager --install "platforms;android-34"
  ./sdkmanager --install "platforms;android-36"
  ./sdkmanager --install "build-tools;34.0.0"
  ./sdkmanager --install "build-tools;36.0.0"
  popd
fi

export ANDROID_HOME=$PWD/bin/Android/Sdk

if [ ! -d $ANDROID_HOME/ndk/27.3.13750724 ]; then
  echo "  Android NDK not found. Installing..."
  echo ""
  pushd $ANDROID_HOME/cmdline-tools/latest/bin
  ./sdkmanager --install "ndk;27.3.13750724"
  popd
fi
export ANDROID_NDK_ROOT=$ANDROID_HOME/ndk/27.3.13750724
export ANDROID_NDK_HOME=$ANDROID_HOME/ndk/27.3.13750724



echo "  Android NDK 27.3.13750724 OK!"

# zipalign.py recommended by f-droid and incorporated there in https://github.com/f-droid/fdroiddata/blob/master/srclibs/reproducible-apk-tools.yml
# so we'll use here. It's been archived (and not mainteined) since 2025.05.12, so we'll always get the right / latest version
if [ ! -d bin/reproducible-apk-tools ]; then
  echo "Fetching reproducible-apk-tools..."
  cd bin
  git clone https://github.com/obfusk/reproducible-apk-tools
  cd ..
fi

./scripts/reproducible_fetch_rust_deps.sh

echo "Env OK for reproducible build!"
echo ""