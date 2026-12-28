# Sodium Density Culling

![banner](https://cdn.modrinth.com/data/cached_images/7be25f4afb6939d0a049742637d8af99fa8260cd_0.webp)

Density Culling is a mod that aims to optimize large groups of entities with a unique method of culling: if you are far enough away from a crowded pen of animals, you won't notice if half of them aren't rendering, essentially implementing LODs for crowds of entities.

This mod implements a cap on the number of entities that can be rendered in a given 16x16x16 block section, assuming the player is at least two chunks away. When the player is up close, rendering is unaffected. There are two built in quality options, LOW, which culls more aggressively, and HIGH, which aims to not be very noticeable while still improving performance at a distance.

When testing both close to and far away from a crowded animal pen, the mod significantly reduces stutter:

![demo](https://i.imgur.com/x1bYCkS.png)

The settings are in `config/sodium_density_culling.properties`; changes apply without a restart.

Built with [RetroFuturaGradle](https://github.com/GTNewHorizons/RetroFuturaGradle). This branch has its own source;
newer Minecraft versions live on the main branch.

| Minecraft | Loader |
|---|---|
| 1.12.2 | Forge |
| 1.7.10 | Forge |

## Building

Needs JDK 25 for Gradle (other JDKs are downloaded as needed).

```
./gradlew build                          # jars into <version>/build/libs/
./gradlew :1.12.2:runClient
./gradlew :1.12.2:runClient -Pplaytest   # the automated in-game checks, results in <version>/run/playtest-client/
```
