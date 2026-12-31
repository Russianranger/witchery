# Witchery (Forge 1.20.1 Port)

**1.1.0-chronicle.12** · [Chronicle 12 changes and save notes](docs/CHRONICLE-12.md)

In the Field Grimoire open **Ledger → Mastery journal** for 35 new objectives and seven chapter rewards. In **The Seven Paths**, pages 75–86 cover the oaths, trials and wand fittings.

[Illustrated Chronicle 12 field guide](docs/Witchery-Chronicle-12-Field-Guide.pdf) · Start on page 2. For returning players, pages 26–41 explain the new choices.

**1.1.0-chronicle.11** adds [Greater paths and wandcraft](docs/GREATER-PATHS.md). Open Field Grimoire → Ledger → Greater paths or carry the book and type `/witcherypaths`. Your training opens fourteen branches, each with its own trial. The 21 new fittings work alongside the original 24 broom and wand parts.

**Chronicle 10** adds [At the Crossroads](docs/CROSSROADS.md). Open Field Grimoire → Ledger → Local affairs to begin. The new chapter covers field uses for Rimeglass, commissions, spirit clues, upgraded companions and the revised defence rules.

This repository is a breadth-first port of the original Witchery mod from Forge 1.7.10 to Forge 1.20.1.

## Chronicle development branch

Combine a book, ink sac, feather and wheat seeds to make a **Field Grimoire**. Open it to begin the optional campaign. Replace the seeds with an amethyst shard to craft **Witchcraft: The Seven Paths**, a 86-page guide in the Witchery book interface.

Each of the seven paths has six ranks. Your first choice comes at rank 3, followed by a vow, a technique and a mastery. Four summonable companion species, eight lunar challenges, opt-in patrols and three bosses with their own equipment accompany the studies.

**Chronicle 9** adds [Glass and Ash](docs/GLASS.md). Use the Field Grimoire on a crystal ball to invite Baba Yaga. Learn three lessons, prepare for Leonard’s tithe, brew six effects and specialize his urn. See pages 68–74 of The Seven Paths. Fourteen furnishings now face the player and all eight Gravewatch heads have distinct models.

**Chronicle 8** adds the [field ledger](docs/LEDGER.md) and [flight, fieldwork and spirit paths](docs/SKYCRAFT.md). Open **Field Grimoire → Ledger** to run a coven, link a homestead, prepare rites, train companions, command the dead and investigate supernatural events. Pages 52–67 of The Seven Paths introduce the new systems. In **Field notes**, search for **Reward** to claim a prize for each completed chapter.

**Chronicle 7** adds [modular brooms, Mystic Branch fittings and Hobgoblin work orders](docs/WORKSHOP.md). See pages 42–51 of The Seven Paths for workshop recipes and controls.

**Chronicle 6** adds [undead transport, Gravewatch, lucid threads, mirror trials and living bark](docs/EXPEDITIONS.md). Pages 36–41 of The Seven Paths explain these systems. This branch targets Craft to Exile 2. For a local profile and standard Forge combat, use the [standalone branch](https://github.com/Russianranger/witchery/tree/feature/standalone-witchery). Install just one edition.

Chronicle 5 ties the 14 branches and 28 techniques to Witchery actions. Raise and rally undead, direct a Shadow strike with the Necromantic Stone, negotiate demon trades, sign imp contracts, extend bottled brews or recover Mystic Branch charges. Bolts, feeding and shifted kills have their own perks. Open **Talents → Craft** in game or read the [illustrated guide](docs/Witchery-Seven-Paths-Guide.pdf) and [action reference](docs/CHRONICLE.md#witchery-actions-and-talents).

The pack target is **Craft to Exile 2, version 2.1.4** on Forge 47.4.23 with Mine and Slash 6.4.13. Install the optional configuration to see all 24 Witchery chapters in FTB Quests under **Development** (default key **U**). The Sleeping Bell tracks eight campaign seals. The Seven Paths tracks 28 talent decisions. Another 22 chapters track 273 field notes. The grimoire always shows your current character’s progress.

[Player guide](docs/CHRONICLE.md) · [Development handoff and verification](HANDOFF.md) · [Craft to Exile 2 configuration](pack/cte2-2.1.4/config)

Use the same Chronicle build on the client and server. Release links and historical test counts below describe upstream Witchery. This branch is in development.

## Local-only builds and testing

**Always build, test, and package Witchery on the local workstation.** Contributors and coding agents should use Java 17, the workstation’s CPU cores, and the existing Gradle cache. This applies to one-off checks, pull requests, and release builds. Do not add or run GitHub Actions workflows for Witchery. Use GitHub to host the source, review changes, and publish locally built JARs.

With dependencies cached, package the reobfuscated release JAR and run the headless Forge tests locally before pushing changes.

```sh
./gradlew --offline jar
./gradlew --offline runGameTestServer
```

If a dependency is missing from the cache, rerun the command locally without `--offline`. Create GitHub releases directly and attach JARs built on the workstation.

- Use `./gradlew compileJava` for routine scaffolding checks.
- When generated resources change, finish `./gradlew runData` first, then run `./gradlew jar` separately so packaging includes the newly generated files.
- Reserve `./gradlew build` for intentional local modpack deployment because it copies the JAR into the configured modpack.
- For client smoke tests, launch Minecraft muted and in the background without taking desktop focus.

## What This Project Is For

- Make the full Witchery feature set playable in Forge 1.20.1 survival and multiplayer.
- Preserve existing Forge 1.20.1 saves and support the Auram modpack.
- Use the original Witchery as the feature inventory and adapt mechanics to modern Forge where practical.

Legacy source used for porting lives in:
- `/Users/cyberpwn/development/workspace/AuramMods/Witchery/old-1.7.10`

## Current Porting Status

Witchery 1.0.0 runs on Minecraft 1.20.1 with Forge 47.4.10 and Java 17. Use the same JAR on the client and dedicated server. The release passed 728 Forge GameTests and packaged survival checks on clean Forge and copied Auram. The Auram progression save reached Death, Dream, Torment, and Mirror and completed the vampire and werewolf trials through rank ten. Original 1.7.10 world import is outside the supported release scope. [Download the JAR](https://github.com/AuramMods/Witchery/releases/tag/v1.0.0) · [Verification results](PORTING.md#forge-1201-release-gates)

Inventory baseline from manifest:
- Blocks: `121`
- Items: `102`
- Fluids: `6`
- Entities: `55`
- Effects/Potions: `44`

## Source of Truth Docs

Use these files in this order each session:

1. `/Users/cyberpwn/development/workspace/AuramMods/Witchery/PORTING_MEMORY.md`
2. `/Users/cyberpwn/development/workspace/AuramMods/Witchery/PORTING.md`
3. `/Users/cyberpwn/development/workspace/AuramMods/Witchery/PORTING_MANIFEST.md`

Roles:
- `PORTING_MEMORY.md`: session-critical reminders and constraints.
- `PORTING.md`: phase checklist and near-term plan.
- `PORTING_MANIFEST.md`: legacy surface map (blocks/items/fluids/registries/anchors).

## How We Work

- Breadth-first, then depth-first.
- Keep compile health at each step.
- Keep the three docs updated whenever scope or status changes.

## How To Check Progress

### 1) Check phase checklist
- Open `/Users/cyberpwn/development/workspace/AuramMods/Witchery/PORTING.md`
- Look at `Phase Checklist` and `Immediate Next Actions`.

### 2) Check current build health
```bash
./gradlew compileJava
```

### 3) Check resource surface coverage (quick sanity)
```bash
find src/main/resources/assets/witchery/blockstates -type f | wc -l
find src/main/resources/assets/witchery/models/block -type f | wc -l
find src/main/resources/assets/witchery/models/item -type f | wc -l
```

### 4) Check working tree changes
```bash
git status --short
```

## Project Structure (Porting-Relevant)

- `/Users/cyberpwn/development/workspace/AuramMods/Witchery/old-1.7.10`: legacy source reference.
- `/Users/cyberpwn/development/workspace/AuramMods/Witchery/src/main/java/art/arcane/witchery/registry`: modern registry scaffolding.
- `/Users/cyberpwn/development/workspace/AuramMods/Witchery/src/main/resources/assets/witchery`: modern assets (blockstates/models/textures/lang).

## Goal

Ship a local build of Witchery for Forge 1.20.1 with working progression, multiplayer, and save persistence. Verify the release JAR on clean Forge and the Auram modpack.
