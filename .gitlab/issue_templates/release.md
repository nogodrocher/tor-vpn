<!--
* Use this template when creating a new release.
-->

## Changelog

```
For the full changelog, please see here:
https://gitlab.torproject.org/tpo/applications/vpn/-/blob/main/CHANGELOG.md
```

## Steps

### Onionmasq

- [ ] Tag `onionmasq`

### Vpn

- [ ] Update version and version code in `app/build.gradle`
  - bump `android.defaultConfig.versionCode` by 1
  - update `android.defaultConfig.versionName` by whatever rules we have here?
- [ ] Update deps in `gradle/libs.versions.toml`
  - update `onionmasq-release/version` to match the above `onionmasq` tag
- [ ] Update `scripts/onionmasq.hash`
  - update contents of this file to the `onionmasq` tag
  - NOTE: onionmasq.hash is actually a git reference, not specifically a hash
- [ ] Update built-in bridges and translations with `scripts/pre_release.sh`
  - run `scripts/pre_release.sh`
  - NOTE: pulling down latest translations from weblate fails (as of December)
    - We're using a report from Weblate to identify which of our translations are good
    - the [work around](https://gitlab.torproject.org/tpo/applications/vpn/-/blob/main/scripts/pre_release.sh?ref_type=heads#L25) is to download the json files manually from [weblate](https://hosted.weblate.org/api/components/tor/tor-vpn/translations/) and run `python3 scripts/get-l10n.py deps/translation -f deps/weblate`
- [ ] Update offline docs
    - Download `artifacts.zip` from https://gitlab.torproject.org/tpo/web/marble/support/-/artifacts from the latest `build` job
    - run `scripts/update-offline-help.sh` with the `artifacts.zip` as an argument`
- [ ] Create merge-request with above changes
- [ ] Merge
- [ ] Tag vpn: `git tag -sa 1.X.0Beta -m "1.x.0Beta release"` and `git push origin tag 1.x.0Beta`

### Building

- [ ] Checkout latest `vpn` tag (`1.X.0Beta`)
- [ ] Build VPN on two build machines:
  - Run `scripts/reproducible_build.sh`
  - Note: One of these should be run on a tb-build-0x machine and have the results published for the signing step
- [ ] Ensure matching hashes on reproducible builds from >= 2 builders

### Code Signing
- [ ] Sign
  - [ ] hand off to signer
    - https://gitlab.torproject.org/tpo/applications/tor-browser-build/-/issues with "Release Prep - Tor VPN" template
  - [ ] results published in https://dist.torproject.org/torvpn/

### Publishing
- [ ] Publish to Play Store
  - Create new Open Testing release
  - Upload .aab
  - Add copy from UX team provided in issue
  - dial up Open Testing to 100%
  - Make sure to "Submit changes for review"
- [ ] Update F-Droid
  - Once new tag and build is published, FDroid `check updates` step may pick it up and apply it automatically 
    - *note: will only be possible once signed build is published at https://dist.torproject.org/torvpn*
    - check: https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/org.torproject.vpn.yml
  - if not and need manual update:
    - clone https://gitlab.com/fdroid/fdroiddata/
    - [ ] edit metadata/org.torproject.vpn.yml
      - Add 4 arch specific stanzas with the new `commit`, `versionName`, and `versionCode` (*note: the versionCode is unique per arch, `versionCode * 10 + archOffset`*)
      - Update `CurrentVersion` and `CurrentVersionCode` at the bottom
      - example: https://gitlab.com/fdroid/fdroiddata/-/commit/e4ad2e359bfa68e281d7590a9cbb0c1f2abc371b
      - Update `CurrentVersion` and `CurrentVersionCode` at the bottom of the file
    - [ ] Create an MR
