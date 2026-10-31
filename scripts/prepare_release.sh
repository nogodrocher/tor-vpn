#!/bin/bash
set -euo pipefail

## Prepares the "Vpn" section of the release template
## (.gitlab/issue_templates/release.md): bumps the app version, points
## the build at the matching onionmasq tag, syncs the rust MSRV, refreshes
## bridges, translations and offline docs. Review and commit the result.

usage() {
    cat <<EOF
Usage: $0 [options] <version>

  <version>                 new tor-vpn versionName, e.g. 1.10.0Beta

Options:
  --onionmasq-version <v>   onionmasq version to use (default: <version>),
                            the onionmasq tag vpn-<v> must exist
  --docs-zip <file>         use a local support site artifacts.zip instead
                            of downloading the latest one
  --skip-l10n               don't update bridges and translations
  --skip-docs               don't update offline docs
  -h, --help                show this help
EOF
}

die() {
    echo "Error: $*" >&2
    exit 1
}

VERSION=""
ONIONMASQ_VERSION=""
DOCS_ZIP=""
SKIP_L10N=0
SKIP_DOCS=0

while [ $# -gt 0 ]; do
    case "$1" in
        --onionmasq-version) ONIONMASQ_VERSION="${2:?--onionmasq-version needs a value}"; shift 2 ;;
        --docs-zip) DOCS_ZIP="${2:?--docs-zip needs a value}"; shift 2 ;;
        --skip-l10n) SKIP_L10N=1; shift ;;
        --skip-docs) SKIP_DOCS=1; shift ;;
        -h|--help) usage; exit 0 ;;
        -*) usage >&2; die "unknown option $1" ;;
        *) [ -z "$VERSION" ] || die "unexpected argument $1"; VERSION="$1"; shift ;;
    esac
done

[ -n "$VERSION" ] || { usage >&2; exit 1; }
ONIONMASQ_VERSION="${ONIONMASQ_VERSION:-$VERSION}"
ONIONMASQ_TAG="vpn-$ONIONMASQ_VERSION"

# Resolve to absolute path before changing directory
if [ -n "$DOCS_ZIP" ]; then
    [[ "$DOCS_ZIP" = /* ]] || DOCS_ZIP="$PWD/$DOCS_ZIP"
    [ -f "$DOCS_ZIP" ] || die "$DOCS_ZIP not found"
fi

cd "$(dirname "$0")/.."

ONIONMASQ_REPO="https://gitlab.torproject.org/tpo/core/onionmasq"
DOCS_ARTIFACTS_URL="https://gitlab.torproject.org/api/v4/projects/tpo%2Fweb%2Fmarble%2Fsupport/jobs/artifacts/main/download?job=build"
APP_GRADLE="app/build.gradle.kts"
LIBS_TOML="gradle/libs.versions.toml"

# GNU sed takes -i with no argument, BSD/macOS sed requires an (empty) backup suffix
if sed --version >/dev/null 2>&1; then
    SED_INPLACE=(sed -i)
else
    SED_INPLACE=(sed -i '')
fi

## Sanity checks

[[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+[A-Za-z]*$ ]] || die "version '$VERSION' doesn't look like e.g. 1.10.0Beta"

REQUIRED_TOOLS=(git curl unzip)
[ $SKIP_L10N -eq 1 ] || REQUIRED_TOOLS+=(python3 jq)
for tool in "${REQUIRED_TOOLS[@]}"; do
    command -v "$tool" >/dev/null || die "$tool is required, please install"
done

git diff --quiet && git diff --cached --quiet || die "working tree has uncommitted changes, commit or stash them first"

git rev-parse -q --verify "refs/tags/$VERSION" >/dev/null && die "tag $VERSION already exists"

CURRENT_NAME=$(sed -n 's/^ *versionName = "\(.*\)"$/\1/p' "$APP_GRADLE")
CURRENT_CODE=$(sed -n 's/^ *versionCode = \([0-9]*\)$/\1/p' "$APP_GRADLE")
[ "$(echo "$CURRENT_NAME" | wc -l)" -eq 1 ] && [ -n "$CURRENT_NAME" ] || die "couldn't find a single versionName in $APP_GRADLE"
[ "$(echo "$CURRENT_CODE" | wc -l)" -eq 1 ] && [ -n "$CURRENT_CODE" ] || die "couldn't find a single versionCode in $APP_GRADLE"
[ "$CURRENT_NAME" != "$VERSION" ] || die "$APP_GRADLE is already at $VERSION"
NEW_CODE=$((CURRENT_CODE + 1))

echo "Checking onionmasq tag $ONIONMASQ_TAG exists..."
git ls-remote --exit-code --tags "$ONIONMASQ_REPO.git" "refs/tags/$ONIONMASQ_TAG" >/dev/null \
    || die "onionmasq tag $ONIONMASQ_TAG not found, tag onionmasq first (see release template)"

## Versions

echo "Bumping $APP_GRADLE: $CURRENT_NAME ($CURRENT_CODE) -> $VERSION ($NEW_CODE)"
"${SED_INPLACE[@]}" \
    -e "s/^\( *versionCode = \)$CURRENT_CODE$/\1$NEW_CODE/" \
    -e "s/^\( *versionName = \)\"$CURRENT_NAME\"$/\1\"$VERSION\"/" \
    "$APP_GRADLE"

echo "Setting onionmasq to $ONIONMASQ_VERSION in $LIBS_TOML and scripts/onionmasq.hash"
grep -q '^onionmasq = ' "$LIBS_TOML" || die "no onionmasq version in $LIBS_TOML"
"${SED_INPLACE[@]}" "s/^onionmasq = \".*\"$/onionmasq = \"$ONIONMASQ_VERSION\"/" "$LIBS_TOML"
echo "$ONIONMASQ_TAG" > scripts/onionmasq.hash

# Use the rust-version (MSRV) cargo enforces for onionmasq-mobile, the crate
# build-ndk.sh builds. rustup needs a full version, so 1.92 becomes 1.92.0
echo "Checking onionmasq MSRV..."
ONIONMASQ_MSRV=$(curl -fsS "$ONIONMASQ_REPO/-/raw/$ONIONMASQ_TAG/crates/onionmasq-mobile/Cargo.toml" \
    | sed -n 's/^rust-version *= *"\([0-9.]*\)"$/\1/p') || true
[[ "$ONIONMASQ_MSRV" =~ ^[0-9]+\.[0-9]+$ ]] && ONIONMASQ_MSRV="$ONIONMASQ_MSRV.0"
CURRENT_MSRV=$(cat scripts/msrv.txt)
if [[ ! "$ONIONMASQ_MSRV" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    echo "WARNING: couldn't read rust-version from onionmasq-mobile's Cargo.toml, check scripts/msrv.txt ($CURRENT_MSRV) manually"
elif [ "$ONIONMASQ_MSRV" != "$CURRENT_MSRV" ]; then
    echo "Updating scripts/msrv.txt: $CURRENT_MSRV -> $ONIONMASQ_MSRV"
    echo "$ONIONMASQ_MSRV" > scripts/msrv.txt
else
    echo "  MSRV $CURRENT_MSRV OK"
fi

## Bridges and translations

if [ $SKIP_L10N -eq 0 ]; then
    echo "Updating bridges and translations..."
    ./scripts/pre_release.sh
fi

## Offline docs

if [ $SKIP_DOCS -eq 0 ]; then
    if [ -z "$DOCS_ZIP" ]; then
        DOCS_TMP="$(mktemp -d)"
        trap 'rm -rf "$DOCS_TMP"' EXIT
        DOCS_ZIP="$DOCS_TMP/artifacts.zip"
        echo "Downloading latest support site build..."
        curl -fsSL -o "$DOCS_ZIP" "$DOCS_ARTIFACTS_URL"
    fi
    ./scripts/update-offline-help.sh "$DOCS_ZIP"
fi

## Summary

echo
if ! grep -q "($VERSION)" CHANGELOG.md; then
    echo "WARNING: CHANGELOG.md has no entry for $VERSION yet"
fi
OFFLINE_HELP="app/src/main/assets/help/offline"
echo "Changes:"
git status --short -- . ":(exclude)$OFFLINE_HELP"
OFFLINE_HELP_CHANGES=$(git status --short -- "$OFFLINE_HELP" | wc -l | tr -d ' ')
[ "$OFFLINE_HELP_CHANGES" -eq 0 ] || echo "  ...and $OFFLINE_HELP_CHANGES files in $OFFLINE_HELP"
cat <<EOF

Review the changes, then e.g.:
  git switch -c release-$VERSION
  git add app gradle scripts
  git commit -s -m "Prepare $VERSION release"
  git push -u <remote> release-$VERSION -o merge_request.create -o merge_request.target=main
EOF
