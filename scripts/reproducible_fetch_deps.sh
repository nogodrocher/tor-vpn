#!/bin/bash

set -e

# Ensure executing in ...../vpn/
cd $(dirname "$0")
cd ..

echo "Fetching Environment..."

# Detect OS and architecture
OS=$(uname -s)
ARCH=$(uname -m)

if ! command -v unzip &>/dev/null; then
  echo "Error: unzip is required, please install"
  exit 1
fi

if ! command -v wget &>/dev/null; then
  echo "Error: wget is required, please install"
  exit 1
fi

# tor-vpn requires Java 21
# Check for system Java 21
SYSTEM_JAVA21=""
if [ "$OS" = "Darwin" ]; then
  JAVA21_HOME=$(/usr/libexec/java_home -v 21 2>/dev/null || true)
  if [ -n "$JAVA21_HOME" ]; then
    SYSTEM_JAVA21="$JAVA21_HOME"
  fi
else
  if [ -d /usr/lib/jvm/java-21-openjdk-amd64 ]; then
    SYSTEM_JAVA21="/usr/lib/jvm/java-21-openjdk-amd64"
  fi
fi

if [ -n "$SYSTEM_JAVA21" ]; then
  echo "  System Java 21 found, using!"
  export PATH="$SYSTEM_JAVA21/bin":$PATH
  export JAVA_HOME="$SYSTEM_JAVA21"
else
  if [ "$OS" = "Darwin" ]; then
    if [ "$ARCH" = "arm64" ]; then
      JDK_DIR="jdk-21.0.1"
      JDK_URL="https://download.java.net/java/GA/jdk21.0.1/415e3f918a1f4062a0074a2794853d0d/12/GPL/openjdk-21.0.1_macos-aarch64_bin.tar.gz"
      JDK_ARCHIVE="openjdk-21.0.1_macos-aarch64_bin.tar.gz"
    else
      JDK_DIR="jdk-21.0.1"
      JDK_URL="https://download.java.net/java/GA/jdk21.0.1/415e3f918a1f4062a0074a2794853d0d/12/GPL/openjdk-21.0.1_macos-x64_bin.tar.gz"
      JDK_ARCHIVE="openjdk-21.0.1_macos-x64_bin.tar.gz"
    fi
    JDK_INNER="${JDK_DIR}.jdk/Contents/Home"
  else
    if [ "$ARCH" = "aarch64" ]; then
      JDK_DIR="jdk-21.0.1"
      JDK_URL="https://download.java.net/java/GA/jdk21.0.1/415e3f918a1f4062a0074a2794853d0d/12/GPL/openjdk-21.0.1_linux-aarch64_bin.tar.gz"
      JDK_ARCHIVE="openjdk-21.0.1_linux-aarch64_bin.tar.gz"
    else
      JDK_DIR="jdk-21.0.2"
      JDK_URL="https://download.java.net/java/GA/jdk21.0.2/f2283984656d49d69e91c558476027ac/13/GPL/openjdk-21.0.2_linux-x64_bin.tar.gz"
      JDK_ARCHIVE="openjdk-21.0.2_linux-x64_bin.tar.gz"
    fi
    JDK_INNER="${JDK_DIR}"
  fi

  if [ ! -d "bin/${JDK_INNER}/bin/" ]; then
    echo "  System Java 21 not found, stop script and install via your package manager if you'd prefer to use now, else will download 3rd party JDK..."
    sleep 3
    echo "  Java 21 not found, attempting to download..."
    mkdir -p bin
    cd bin
    curl "$JDK_URL" -o "$JDK_ARCHIVE"
    tar -xzf "$JDK_ARCHIVE"
    rm "$JDK_ARCHIVE"
    cd ..
  fi
  export PATH="$PWD/bin/${JDK_INNER}/bin/":$PATH
  export JAVA_HOME="$PWD/bin/${JDK_INNER}"
fi

echo "  Java 21 OK!"

if [ ! -d bin/Android/Sdk ]; then
  echo "  Android SDK not found. Installing..."
  echo ""
  # Determine platform-specific cmdline-tools
  if [ "$OS" = "Darwin" ]; then
    CMDLINE_TOOLS_PLATFORM="mac"
  else
    CMDLINE_TOOLS_PLATFORM="linux"
  fi
  CMDLINE_TOOLS_ZIP="commandlinetools-${CMDLINE_TOOLS_PLATFORM}-13114758_latest.zip"

  mkdir -p bin/Android/Sdk/cmdline-tools
  pushd bin/Android/Sdk/cmdline-tools
  wget -O "$CMDLINE_TOOLS_ZIP" "https://dl.google.com/android/repository/${CMDLINE_TOOLS_ZIP}"
  # todo: if no unzip, fails, and further runs thinks the ndk is installed
  unzip -qq "$CMDLINE_TOOLS_ZIP"
  mv cmdline-tools latest
  cd latest/bin
  yes | ./sdkmanager --licenses
  ./sdkmanager --install "platforms;android-37.2"
  ./sdkmanager --install "build-tools;36.0.0"
  popd
fi

export ANDROID_HOME=$PWD/bin/Android/Sdk

# zipalign.py recommended by f-droid and incorporated there in https://github.com/f-droid/fdroiddata/blob/master/srclibs/reproducible-apk-tools.yml
# so we'll use here. It's been archived (and not mainteined) since 2025.05.12, so we'll always get the right / latest version
if [ ! -d bin/reproducible-apk-tools ]; then
  echo "Fetching reproducible-apk-tools..."
  cd bin
  git clone https://github.com/obfusk/reproducible-apk-tools
  cd ..
fi

echo "Env OK for reproducible build!"
echo ""
