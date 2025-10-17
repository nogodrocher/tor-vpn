#!/bin/bash

## This script should be called before each tor-vpn release 
## and resulting changes should be committed to keep translations
## and pre-shipped bridges up-to-date.

# Get Translations dep
mkdir -p deps
cd deps

if [ ! -d "translation" ]; then
  git clone https://gitlab.torproject.org/tpo/translation.git --branch tor-vpn  --single-branch
fi

cd ..

# fetch translations
python3 scripts/get-l10n.py deps/translation

# fetch bridges
./scripts/fetch_default_bridges.sh