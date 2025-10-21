<!--
* Use this issue template for creating a new release.
-->

### Release 1.x.xXXXX

#### Steps

- [ ] Tag `onionmasq`
- [ ] Update version and version code in `app/build.gradle`
- [ ] Update deps in `gradle/libs.versions.toml`
- [ ] Update `scripts/onionmasq.hash`
- [ ] Update built-in bridges and translations with `scripts/pre_release.sh`
- [ ] Commit all updates in pre release MR
- [ ] Tag vpn
- [ ] Get matching hashes on reproducible builds from >= 2 builders
- [ ] Sign
  - [ ] hand off to signer
  - [ ] results published in https://dist.torproject.org/torvpn/
- [ ] Publish to play store
- [ ] Update F-Droid