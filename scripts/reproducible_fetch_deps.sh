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

if ! command -v curl &>/dev/null; then
  echo "Error: curl is required, please install"
  exit 1
fi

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
  curl "https://dl.google.com/android/repository/${CMDLINE_TOOLS_ZIP}" -o "$CMDLINE_TOOLS_ZIP"
  # todo: if no unzip, fails, and further runs thinks the ndk is installed
  unzip -qq "$CMDLINE_TOOLS_ZIP"
  mv cmdline-tools latest
  cd latest/bin
  yes | ./sdkmanager --licenses
  ./sdkmanager --install "platforms;android-36"
  ./sdkmanager --install "platforms;android-37.0"
  ./sdkmanager --install "build-tools;36.0.0"
  ./sdkmanager --install "build-tools;37.0.0"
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
