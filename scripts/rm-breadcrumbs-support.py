#!/usr/bin/env python3

from pathlib import Path
import re
import sys

OFFLINE = Path("app/src/main/assets/help/offline")
APPLY = "--apply" in sys.argv

# Find breadcrumb nav
breadcrumb_re = re.compile(
    r'<ol\b'
    r'(?=[^>]*\bclass\s*=\s*["\'][^"\']*\bbreadcrumb\b[^"\']*["\'])'
    r'[^>]*>'
    r'(?P<body>.*?)'
    r'</ol>',
    re.IGNORECASE | re.DOTALL,
)

# look for first list item, keep newline before it
first_item_re = re.compile(
    r'[ \t]*<li\b(?P<attrs>[^>]*)>'
    r'(?P<inner>.*?)'
    r'</li>'
    r'[ \t]*(?:\r?\n)?',
    re.IGNORECASE | re.DOTALL,
)

# Navigation links pointing outside the offline content
parent_href_re = re.compile(r'href="\.\./\."')


def is_breadcrumb_item(match):
    attrs = match.group("attrs")
    inner = match.group("inner")

    # Must be a breadcrumb list item containing a link.
    has_class = re.search(
        r'\bclass\s*=\s*["\'][^"\']*\bbreadcrumb-item\b',
        attrs,
        re.IGNORECASE,
    )
    has_link = re.search(r'<a\b', inner, re.IGNORECASE)

    return has_class and has_link


# Every page of the root and all locale Tor VPN trees (<locale>/tor-vpn/**)
files = sorted(
    path
    for path in OFFLINE.rglob("*.html")
    if "tor-vpn" in path.parts
)

changed = 0
skipped = 0

for path in files:
    original = path.read_text(encoding="utf-8")
    content = original

    breadcrumb = breadcrumb_re.search(content)

    if not breadcrumb:
        print(f"SKIP breadcrumb (none found): {path}")
        skipped += 1
    else:
        body = breadcrumb.group("body")
        first_item = first_item_re.search(body)

        if not first_item or not is_breadcrumb_item(first_item):
            print(f"SKIP breadcrumb (unexpected first item): {path}")
            skipped += 1
        else:
            # Remove only the first breadcrumb item.
            new_body = body[:first_item.start()] + body[first_item.end():]
            content = (
                content[:breadcrumb.start("body")]
                + new_body
                + content[breadcrumb.end("body"):]
            )

    # Replace href="../." with href="."
    content = parent_href_re.sub('href="."', content)

    if content == original:
        continue

    changed += 1
    print(f"{'CHANGE' if APPLY else 'WOULD CHANGE'}: {path}")

    if APPLY:
        path.write_text(content, encoding="utf-8")

print()
print(f"{changed} file(s) {'changed' if APPLY else 'would change'}.")
print(f"{skipped} breadcrumb skip(s).")

if not APPLY:
    print("\nPreview. Run with --apply to modify files.")
