# Changelog

## 1.0.2

- Added 26.2 and 26.3 versions

## 1.0.1

- Updated to 26.4.1

## 1.0.0

- First release
- Caps how many entities of one type render per section at a distance
- Settings page in Sodium's video settings (1.21.1 and later)
- Config in `config/sodium_density_culling.properties`, reloads live

## 0.1.0 (unreleased)

- Density culling: per 16x16x16 section and entity type, draw at most `max` entities beyond each distance tier
  (default 16 blocks: 8, 32 blocks: 4), with a stable choice that doesn't flicker.
- Settings in `config/sodium_density_culling.properties`, reloaded while the game runs.
