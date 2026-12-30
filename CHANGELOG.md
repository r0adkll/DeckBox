# Change Log

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

TODO: Use https://github.com/ffurrer2/extract-release-notes when crafting a release

## [Unreleased]

### Added

- `scripts/setup-desktop-signing`, a guided set-up for signing and notarising the macOS desktop app, and `-Pdeckbox.desktop.sign=true` to sign a build. Builds are unsigned without that flag.

### Changed

### Deprecated

### Removed

### Fixed

- The query that removes a card from a booster pack deleted from the deck cards table instead.
- HP, retreat cost, attack cost and attack damage filters no longer corrupt the card search query
- Card details show an error instead of loading forever when similar cards or evolutions fail to load

### Other Notes & Contributions


## [2.0.0] - 2023-10-01

### Changed

- Everything. _TBD_
