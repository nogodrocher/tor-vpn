#!/bin/bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ZIP_FILE="${1:?Usage: $0 <path-to-artifacts.zip>}"
# Resolve to absolute path before changing directory
[[ "$ZIP_FILE" = /* ]] || ZIP_FILE="$PWD/$ZIP_FILE"
cd "$REPO_ROOT"

OFFLINE_DIR="app/src/main/assets/help/offline"
TMPDIR_EXTRACT="$(mktemp -d)"

trap 'rm -rf "$TMPDIR_EXTRACT"' EXIT

# GNU sed takes -i with no argument, BSD/macOS sed requires an (empty) backup suffix
if sed --version >/dev/null 2>&1; then
    SED_INPLACE=(sed -i)
else
    SED_INPLACE=(sed -i '')
fi

# Find all */tor-vpn/ paths in the zip (includes root and locale subdirs)
TORVPN_PATTERNS=$(unzip -l "$ZIP_FILE" | grep '/tor-vpn/' | sed 's/.* public/public/' | sed 's|/tor-vpn/.*|/tor-vpn/*|' | grep -v "Archive: " | sort -u)

echo "Extracting $ZIP_FILE..."
EXTRACT_ARGS=()
while IFS= read -r pattern; do
    EXTRACT_ARGS+=("$pattern")
done <<< "$TORVPN_PATTERNS"
unzip -q "$ZIP_FILE" "${EXTRACT_ARGS[@]}" 'public/css/*' 'public/fonts/*' 'public/images/*' 'public/static/*' -d "$TMPDIR_EXTRACT"

# Replace root tor-vpn
echo "Replacing tor-vpn..."
rm -rf "$OFFLINE_DIR/tor-vpn"
cp -R "$TMPDIR_EXTRACT/public/tor-vpn" "$OFFLINE_DIR/tor-vpn"

# Replace locale tor-vpn dirs
for locale_dir in "$TMPDIR_EXTRACT"/public/*/tor-vpn; do
    [ -d "$locale_dir" ] || continue
    locale=$(basename "$(dirname "$locale_dir")")
    # Skip non-locale dirs (css, fonts, static, tor-vpn itself)
    case "$locale" in css|fonts|images|static) continue ;; esac
    echo "Replacing $locale/tor-vpn..."
    mkdir -p "$OFFLINE_DIR/$locale"
    rm -rf "$OFFLINE_DIR/$locale/tor-vpn"
    cp -R "$locale_dir" "$OFFLINE_DIR/$locale/tor-vpn"
done

# Replace shared assets
for dir in css fonts images static; do
    if [ -d "$TMPDIR_EXTRACT/public/$dir" ]; then
        echo "Replacing $dir..."
        rm -rf "$OFFLINE_DIR/$dir"
        cp -R "$TMPDIR_EXTRACT/public/$dir" "$OFFLINE_DIR/$dir"
    fi
done

ASSET_BASE="file:///android_asset/help/offline"

# Rewrite relative paths in HTML files to absolute WebView paths
echo "Rewriting asset paths for Android WebView..."
find "$OFFLINE_DIR" -name '*.html' -exec "${SED_INPLACE[@]}" \
    -e "s|\.\./\(\.\./\)*css/|${ASSET_BASE}/css/|g" \
    -e "s|\.\./\(\.\./\)*fonts/|${ASSET_BASE}/fonts/|g" \
    -e "s|\.\./\(\.\./\)*images/|${ASSET_BASE}/images/|g" \
    -e "s|\.\./\(\.\./\)*static/|${ASSET_BASE}/static/|g" \
    -e '/<link[^>]*rel="preload"[^>]*as="font"[^>]*>/d' \
    -e 's|?h=[0-9a-f]*"|"|g' \
    {} +


# Replace href="../." with href="." (navigation links pointing outside offline content)
echo "Fixing parent-dir navigation links..."
find "$OFFLINE_DIR" -name '*.html' -exec "${SED_INPLACE[@]}" \
    's|href="\.\./\."|href="."|g' \
    {} +

# Rewrite font paths in CSS files
find "$OFFLINE_DIR/css" -name '*.css' -exec "${SED_INPLACE[@]}" \
    -e "s|url(\.\./\(\.\./\)*fonts/|url(${ASSET_BASE}/fonts/|g" \
    {} +

# Remove Support breadcrumb (see #599)
echo "Removing Support breadcrumb..."
find "$OFFLINE_DIR" -type f -name '*.html' -print0 |
    xargs -0 perl -0777 -i -pe '
        s~(<ol class="breadcrumb">\s*)<li\b[^>]*>\s*<a\b[^>]*>\s*Support\s*</a>\s*</li>\s*~$1~s;
    '

# Remove Edit this page, Give feedback and Permalink
echo "Removing article action links..."
find "$OFFLINE_DIR" -name '*.html' -exec perl -0777 -i -pe '
    s~<div class="nav-link">\s*<a\b(?=[^>]*aria-label="(?:Edit this page|Give feedback|Permalink)")[\s\S]*?</div>\s*~~g;
' {} \;

echo "Done. Updated offline help files in $OFFLINE_DIR"
