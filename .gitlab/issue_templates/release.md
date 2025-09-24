<!--
* Use this issue template for creating a new release.
-->

### Release 1.x.xXXXX

#### Steps

- [ ] Tag `onionmasq`
- [ ] Update version and version code in `app/build.gradle`
- [ ] Update deps in `gradle/libs.versions.toml`
- [ ] Update `scripts/onionmasq.hash`
- [ ] Update built-in bridges with `scripts/fetch_default_bridges.sh`
- [ ] Update `scripts/translation.hash`
- [ ] Run and include `python3 scripts/get-l10n.py`
    - do not include `cs` and `sk` as they are not ready and have errors as of last check
- [ ] Tag vpn
- [ ] Get matching hashes on reproducible builds from >= 2 builders
- [ ] Sign
  - [ ] hand off to signer
  - [ ] results published in https://dist.torproject.org/torvpn/
- [ ] Publish to play store
- [ ] Update F-Droid