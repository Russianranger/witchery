# Witchery Chronicle development handoff

Updated 30 December 2026 · [Player guide](docs/CHRONICLE.md) · [Craft to Exile configuration](pack/cte2-2.1.4/config)

## Start here

**Verified on this branch** · 739 of 739 Forge regression tests passed on 47.4.10. All 11 targeted tests passed on 47.4.23 with the 14-mod Craft to Exile subset. The targeted run includes seven tests from the larger suite. These are headless development-server results. Full-pack client play and migration of an existing save remain unverified.

The working branch is `Russianranger/witchery` → `feature/supernatural-progression`. Base revision `08fb43c3` is the user’s Auram 1.0.8 fork. The development version is **1.0.8-chronicle.1** on Minecraft 1.20.1 and Java 17. This branch has no published release. Its Forge channel uses protocol 104, so server and client need matching builds.

Start in a disposable survival world. Craft a book, ink sac and feather together, open the Field Grimoire, break three mature witch crops and seal the first Journey page. The Chronicle only starts tracking a character when the book is first used. Night challenges require a second opt-in. All added gameplay runs locally with no external service or account.

## What is implemented

| Area | Code entry point | Behavior |
| --- | --- | --- |
| Progression | [ChronicleRules](src/main/java/art/arcane/witchery/chronicle/ChronicleRules.java) and [Chronicle](src/main/java/art/arcane/witchery/chronicle/Chronicle.java) | Seven studies with independent three-rank training. Changing paths preserves training and the shared path cooldown. Existing transformations and Dream travel gate supernatural abilities. |
| Event credit | [ChronicleEvents](src/main/java/art/arcane/witchery/chronicle/ChronicleEvents.java), WitchCropBlock, WitcheryEventHooks, RiteHeartBlockEntity, Vampirism, DreamTravel | Credit mature player harvests, eligible kills, completed rites, positive blood gain, Dream returns and End arrival. No client packet can post training counts. |
| Companions | [FamiliarBinding](src/main/java/art/arcane/witchery/familiar/FamiliarBinding.java) and [Gifts](src/main/java/art/arcane/witchery/chronicle/Gifts.java) | Live bound cat, owl or toad within 16 blocks. Species-based trust reaches four optional aspects. Raven, Snake, Wolf and Imp are talents, with no new mobs or textures in this build. |
| Night events | Chronicle, ChronicleEvents and Gifts | Eight phase-linked challenges with contextual effects. The Overworld supplies the clock in both supported dimensions. Player checks are staggered over 200 ticks. One victory per character per world day, recorded before awarding ordinary seeds. |
| Field Grimoire | [Item and messages](src/main/java/art/arcane/witchery/chronicle/FieldGrimoire.java) and [client screen](src/main/java/art/arcane/witchery/client/GrimoireScreen.java) | Four tabs with standard focusable buttons. Only initial item use opens a screen. Refreshes and actions require a held book and valid indices. The server rechecks the displayed profile, action, cooldown and eligibility. |
| RPG bridge | [ExileCharacter](src/main/java/art/arcane/witchery/integration/ExileCharacter.java) | A read-only lookup of `Load.Unit(Entity).getLevel()` and `Load.player(Player).characters.current`. RPG lookup errors pause the profile and log one warning. Without Mine and Slash, the standalone profile ignores level gates. |
| Optional overlay | [Pack files](pack/cte2-2.1.4/config) | The Sleeping Bell links eight FTB Quests to the eight seal advancements. Open Loader supplies three Mine and Slash dimension records and a Better Combat dagger moveset for the Arthana. |

## Save and balance boundaries

- Forge player persistent data under `PlayerPersisted.WitcheryChronicleV1` contains `local` or `slot_<number>`. Each has its own path, training, bond counts, watch, victories, recovery timers and seal count. Do not rename the path or species enum constants or reorder the chapters without a migration. The game clock governs cooldowns. The Overworld daylight clock governs event windows.
- Reusing a deleted Mine and Slash slot reuses the stored profile. Base Witchery vampirism, lycanthropy, familiar binding and physical inventory remain governed by their original systems. The new character separation covers the Chronicle fields only.
- Vanilla advancements and FTB teams can outlive an RPG slot change. The grimoire is authoritative. FTB has no additional rewards. Do not infer character progress from a completed team task.
- The [2.1.4 client export](https://www.curseforge.com/minecraft/modpacks/craft-to-exile-2/files/8853074) pins Forge 47.4.23 and Mine and Slash 6.4.13 (file 8852784). Its compatibility preset is `ORIGINAL_MODE` with `DAMAGE_OVERRIDE`. The new gifts emphasize control, scouting and survival. Combat formulas, XP, affixes, global loot multipliers and class trees remain unchanged. The Arthana moveset alone does not guarantee RPG damage scaling.
- The three server options and rollback steps are in the [guide](docs/CHRONICLE.md#server-settings-and-removal). Existing owners who never open a grimoire retain the base experience apart from the compatibility changes below.

## DoomCat behavior review

The [DoomCat 0.1.69 changelog](https://www.curseforge.com/minecraft/mc-mods/witchery-unofficial-port/files/10705793) supplied behavior targets. This branch implements them independently against Auram. It includes no DoomCat JAR, decompiled source or assets.

- Exact villager comparisons in sacrifice recipes and creature powers accept MCA’s living male and female residents when mod integration is enabled. Inherited villager and mob checks already cover several other paths. The bridge deliberately excludes zombie villagers. Exercise every blood, goblet, taglock and werewolf interaction on the full pack before declaring parity.
- Wolf Altar rank eight counts Piglins, Piglin Brutes and Hoglins alongside Zombified Piglins. Its count target stays at 30.
- An owl turns back with its parcel if the recipient disappears or the outbound leg reaches 2,400 ticks. Elapsed time survives saves. Distant landing searches are throttled. Valid deliveries retain their seed-specific item lifetimes.
- Dream atmosphere updates skip redundant sky work when the mode is unchanged. No performance percentage has been measured. The dedicated GameTest launches exercise server-side class loading. The other fork’s startup crash was not reproduced on this baseline.

## Build and verification

Use JDK 17 and the wrapper (Gradle 8.8). Use the repository’s local workstation workflow. The ordinary `build` task deploys to a machine-specific directory, so packaging uses the individual tasks below. Run data generation and packaging separately.

```sh
./gradlew --offline runData -x downloadAssets
./gradlew --offline jar reobfJar
python3 tools/pack_chronicle.py --jar build/libs/witchery-1.0.8-chronicle.1.jar
./gradlew --offline runGameTestServer -x downloadAssets
```

With an empty Gradle cache, first allow dependency resolution and ensure the local Minecraft assets index exists. The headless checks here used the 1.20.1 index and skipped client asset downloads. The optional ZIP is written to `build/distributions/witchery-chronicle-cte2-2.1.4.zip`. It contains only the six configuration files. Use `python3 tools/pack_chronicle.py --check` for a source-only check. Review any data generator diffs for unrelated ordering changes.

### Pack smoke test

With Python 3.11 or newer, pass the directory containing the pack’s `mods`, `config` and `defaultconfigs` folders.

```sh
python3 tools/cte_smoke.py "/path/to/Craft to Exile 2"
```

The runner builds in a disposable directory, selects 14 local mods by ID, reads the pack’s quest settings, chapter groups and combat preset, then applies this fork’s configuration there. It does not modify the instance or copy any save. Use `--offline` once Forge 47.4.23 and its dependencies are cached. The optional `--gradle` argument accepts an absolute Gradle executable path. The scratch project supplies a default mixin reference map so ForgeGradle translates MCA’s production method names during development. The installed JARs stay intact. The pack tests and their direct references to third-party APIs stay outside the normal mod classpath.

The test uses Mine and Slash, its Compatibility add-on, Library of Exile, Dungeon Realm, The Harvest, Ancient Obelisks, Curios, Player Animator, Architectury, MCA, FTB Library, FTB Teams, FTB Quests and Open Loader. It exercises the new chapter in isolation with the pack’s chapter groups. The complete modpack, Better Combat animation and client GUI require separate testing.

### Results

- The Java 17 compile, data generation, reobfuscated mod JAR and configuration archive succeeded. The archive validator compared grimoire models, recipe, dimensions and all eight advancement resources against the packaged JAR.
- The seven Chronicle GameTests passed with Forge 47.4.23, Mine and Slash 6.4.13 and its six required mods. This includes a live level and slot lookup on a server test player. Separate simulated profiles exercise isolation, gates and NBT restoration.
- FTB Library from the pack parsed all eight tasks. Across the shipped 21 quest chapters and chapter groups, 2,646 existing IDs were checked against the 17 new IDs. No collisions were found.
- **The 14-mod Forge 47.4.23 run passed all 11 tests.** Mine and Slash unlocked Hunter on a real test entity’s level change from 9 to 10 with its earlier training intact. MCA 7.6.26 supplied both resident types. FTB Quests 2001.4.22 loaded eight quests and their ordered dependencies and advancement IDs. Open Loader 19.0.5 and the Mine and Slash registry resolved all three dimension IDs and level ranges. When the configuration was outside the test working directory, the two overlay tests correctly failed.
- The server log reported an unavailable client animation layer from Mine and Slash’s PlayerAnimMixin, and Mojang’s public key service was unavailable in the offline environment. Both were nonfatal. Joining an authenticated multiplayer server has not been tested.
- The full Forge 47.4.10 regression run completed all 739 tests successfully in 8 minutes 23 seconds including Gradle startup and world saves. The test server uses an in-memory copy of the loaded Witchery settings to avoid file watcher reloads during same-tick config assertions. The Snowbell test waits until its chunk can track the drops before polling entities. Neither change alters production loot or server settings. A full run on a machine with a default Java heap of about 2.4 GiB slowed sharply after 650 cases. The passing run used the following command in a shell with about 10 GiB available. The game JVM has its own heap limit separate from the daemon. Run one server at a time on memory-constrained hosts.

```sh
JAVA_TOOL_OPTIONS="-XX:ActiveProcessorCount=8 -Xmx5300m" ./gradlew --offline --max-workers 3 -Dorg.gradle.jvmargs=-Xmx2g runGameTestServer -x downloadAssets --info
```

## Next playtest

1. Duplicate a real Craft to Exile 2.1.4 instance and test with a fresh world. Compare normal boot and dedicated join with the same Chronicle JAR. Check the four tabs at small GUI scale, gamepad navigation, long labels, cooldown refresh, closing on lag and shift-use. Grimoire content is currently English.
2. Earn the garden seal, die, reconnect and switch slots twice. Confirm the correct active study and cooldown. Compare individual seals against a two-player FTB team. Test deletion and re-creation of a slot separately.
3. Compare a mature crop block break with the pack’s right-click harvest shortcut. Verify no credit on immature crops, canceled rites, passive machines, a dismissed pet or a second player’s familiar. Test positive blood gain and wolf-form kills on real characters.
4. Watch all eight phases, skip one night, relog mid-challenge, move between the Nether and Overworld and repeat with night events disabled. Compare combat pacing and actual mob levels in Dream, Mirror and Torment against adjacent pack content. Test Arthana attacks, brews and curses against scaled enemies.
5. Profile the Dream and long owl flights on the intended hardware. Future work can focus on distinctive familiar behaviors, additional physical species and bespoke encounters once these tests establish a baseline. Keep independent rights and distribution review separate from repository access.
