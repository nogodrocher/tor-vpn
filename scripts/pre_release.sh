#!/bin/bash

## This script should be called before each tor-vpn release 
## and resulting changes should be committed to keep translations
## and pre-shipped bridges up-to-date.

# fetch translations
./gradlew :app:fetchTranslations

# fetch bridges
./gradlew :app:fetchDefaultBridges
