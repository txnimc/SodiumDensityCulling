# Changelog

## Unreleased

- A settings page in Sodium's video settings (Sodium 0.8+, Minecraft 1.21.1 and later; Sodium stays optional), with
  `enabled` and `tiers` as one Mode control: Off, High, Low (`16:6, 32:2, 64:1`), and Custom for other tiers.
- Default tiers are now `16:8, 32:4, 64:2` (the High preset). Existing settings files keep their tiers.

## 0.1.0

- Density culling: per 16x16x16 section and entity type, draw at most `max` entities beyond each distance tier
  (default 16 blocks: 8, 32 blocks: 4), with a stable choice that doesn't flicker.
- Settings in `config/sodium_density_culling.properties`, reloaded while the game runs.
