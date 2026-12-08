# Sodium Density Culling

Crowded animal pens are expensive to draw: forty sheep in one small pen are forty models every frame. This client-side
mod caps how many entities of the same kind are drawn in each 16x16x16 section once you're far enough away, like a
level of detail for crowds. Up close you see every animal; from a distance you see a few, which reads the same.

- **Tiers** (default `16:8, 32:4, 64:2`): a section at least 16 blocks from yours draws at most 8 of each kind, at
  least 32 blocks away at most 4, at least 64 away at most 2. Any number of tiers.
- **No flicker.** Which animals stay is decided by a hash of their UUID, so it's the same every frame. It only changes
  when you cross into another section, or an animal leaves its pen's section (with a 2-block grace margin at section
  borders). The 4 shown at the far tier are always among the 8 shown at the near tier.
- **Per kind.** A cow in a sheep pen is never hidden because of the sheep. Players, riders and their mounts, named
  animals and armor stands are never hidden.
- Only drawing is skipped: hidden animals still move, make sounds and can be hit. Nothing changes on the server, and
  the mod isn't needed there. Works with or without Sodium (it doesn't need it).

## Settings

`config/sodium_density_culling.properties`, a plain properties file created on first launch with every setting
explained. Edits apply while the game runs (within a second).

With Sodium 0.8 or newer (Minecraft 1.21.1 and later) the settings are also on a page of Sodium's video settings
screen. There `enabled` and `tiers` are one **Mode** control: Off, High (the default tiers) or Low (`16:6, 32:2, 64:1`,
hides more), plus Custom while the file has other tiers. `update_ticks` and `debug` are only in the file. Sodium stays
optional: without it the mod works the same and the page is never loaded.

| setting | default | |
|---|---|---|
| `enabled` | `true` | |
| `tiers` | `16:8, 32:4, 64:2` | `distance:max` pairs; empty for no culling |
| `per_type` | `true` | count each entity type separately |
| `only_living` | `true` | `false` also culls item frames, dropped items, minecarts |
| `keep_named` | `true` | never cull name-tagged entities |
| `excluded_entities` | `minecraft:armor_stand` | ids never culled |
| `boundary_margin` | `2.0` | blocks an entity may stray out of its section before it counts for the next one |
| `update_ticks` | `2` | how often the hidden set is recomputed |
| `debug` | `false` | log hidden counts every 5 s |

## Seeing it

`python dev/playtest/playtest.py client --target 26.4-fabric --script dev/playtest/client/pens.txt` builds a pen of 20
sheep and one of 20 cows far apart, checks that 20 / 8 / 4 of them are drawn from the three distances, that the hidden
ones don't change while the animals wander, and takes screenshots (with culling off for comparison) into
`dev/playtest/out/26.4-fabric-client-pens/shots/`. The world keeps the pens: start the game and open the "playtest"
world to walk around them yourself.

Built from one source tree for Fabric, NeoForge and Forge across Minecraft versions with
[Stonecutter](https://stonecutter.kikugie.dev/). See
`dev/playtest/README.md` for the automated playtests.

| Minecraft | Loaders |
|---|---|
| 26.4 | Fabric, NeoForge |
| 26.1.2 | Fabric, NeoForge |
| 1.21.1 | Fabric, NeoForge |
| 1.20.1 | Fabric, Forge |

## Building

Needs JDK 25 for Gradle (other JDKs are downloaded as needed).

```
./gradlew dist          # all jars into dist/
./gradlew :26.4-fabric:runClient
```
