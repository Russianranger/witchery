# Witchery Chronicle development handoff

Updated 30 December 2026 · [Player guide](docs/CHRONICLE.md) · [Craft to Exile configuration](pack/cte2-2.1.4/config)

## Start here

**Verification** · The current build targets Craft to Exile 2 version **2.1.4** on Forge **47.4.23**. A clean test server using 14 of the pack’s 407 manifest entries passed all **19** selected tests. Fourteen of these also run in the baseline Forge suite. The full baseline suite passed **746 of 746** tests on Forge 47.4.10. These results cover headless development servers. Full-pack client play and migration of an existing save remain unverified.

The working branch is `Russianranger/witchery` → `feature/supernatural-progression`. Base revision `08fb43c3` is the user’s Auram 1.0.8 fork. The development version is **1.0.8-chronicle.2** on Minecraft 1.20.1 and Java 17. This branch has no published release. Its Forge channel uses protocol 105, so server and client need matching builds.

Start in a disposable survival world. Craft a book, ink sac and feather together, open the Field Grimoire, break three mature witch crops and seal the first Journey page. The Chronicle only starts tracking a character when the book is first used. Night challenges require a second opt-in. Hostile patrols and summons require explicit consent on Nights page 2 after sealing Chalk and flame. All added gameplay runs locally with no external service or account.

## Milestones 1 through 4

1. **Physical familiars.** Craft each of the four new charms, then use the existing binding and calling rites. The [companion test](src/gameTest/java/art/arcane/witchery/chronicle/CompanionTests.java) checks every species through dismissal and recall. It explicitly clears the arrival block and waits until the summoner is tracked. Calling into an obstruction still fails.
2. **Specialization trees.** Choose a rank-2 branch and a rank-3 vow per study, with one active study. The [talent test](src/gameTest/java/art/arcane/witchery/chronicle/ChronicleTests.java) covers the two locks, paid reset, retained cooldown and drawbacks.
3. **World encounters.** Invite hostile patrols on Nights page 2, then summon on pages 3–5. The [encounter tests](src/gameTest/java/art/arcane/witchery/chronicle/EncounterTests.java) check consent, the spawn cost, shared nightly cap, dawn, expiration and profile identity.
4. **Craft to Exile 2 equipment.** [Relic tests](src/gameTest/java/art/arcane/witchery/chronicle/RelicTests.java) cover drops, all twelve recipes, equipped slots, base attacks and shared recovery. [Pack tests](tools/packtest/PackInteropTests.java) check live level thresholds and damage against hostile mobs. The full client playtest remains milestone 5.

## What is implemented

| Area | Code entry point | Behavior |
| --- | --- | --- |
| Progression | [ChronicleRules](src/main/java/art/arcane/witchery/chronicle/ChronicleRules.java) and [Chronicle](src/main/java/art/arcane/witchery/chronicle/Chronicle.java) | Seven studies with independent three-rank training. Changing paths preserves training and the shared path cooldown. Existing transformations and Dream travel gate supernatural abilities. |
| Event credit | [ChronicleEvents](src/main/java/art/arcane/witchery/chronicle/ChronicleEvents.java), WitchCropBlock, WitcheryEventHooks, RiteHeartBlockEntity, Vampirism, DreamTravel | Credit mature player harvests, eligible kills, completed rites, positive blood gain, Dream returns and End arrival. No client packet can post training counts. |
| Companions | [FamiliarBinding](src/main/java/art/arcane/witchery/familiar/FamiliarBinding.java) and [Gifts](src/main/java/art/arcane/witchery/chronicle/Gifts.java) | Charm companions extend WitchPet. The four new species append IDs 4–7 and preserve IDs 1–3. All seven can use their own gift immediately. The four cross-species aspects still unlock with trust. The 16-block check still requires a live summoned familiar. |
| Talents | [Specializations](src/main/java/art/arcane/witchery/chronicle/Specializations.java) | Seven pairs of rank-2 branches. Each gives a boon and drawback. Rank 3 unlocks one of two vows. The fifth page spends an offhand amethyst shard to reset just that study. |
| Patrols | [Encounters](src/main/java/art/arcane/witchery/chronicle/Encounters.java) and [NightAdversary](src/main/java/art/arcane/witchery/chronicle/NightAdversary.java) | One group on six of eight nights. One optional boss per night. Separate daily limits from the challenge. Attackers persist the player, slot, night, phase change and expiration. |
| Equipment | [Regalia](src/main/java/art/arcane/witchery/chronicle/Regalia.java) and [RelicFocus](src/main/java/art/arcane/witchery/chronicle/RelicFocus.java) | Twelve fixed recipes, pair effects, full sets, three boss drops and one shared focus cooldown. Server checks path access, stage, RPG level, visibility, hostility and target distance. |
| Night events | Chronicle, ChronicleEvents and Gifts | Eight phase-linked challenges with contextual effects. The Overworld supplies the clock in both supported dimensions. Player checks are staggered over 200 ticks. One victory per character per world day, recorded before awarding ordinary seeds. |
| Field Grimoire | [Item and messages](src/main/java/art/arcane/witchery/chronicle/FieldGrimoire.java) and [client screen](src/main/java/art/arcane/witchery/client/GrimoireScreen.java) | Six tabs with standard focusable buttons. Only initial item use opens a screen. Refreshes and actions require a held book and valid indices. The server rechecks the displayed profile, action, cooldown and eligibility. |
| RPG bridge | [ExileCharacter](src/main/java/art/arcane/witchery/integration/ExileCharacter.java) | A read-only lookup of `Load.Unit(Entity).getLevel()` and `Load.player(Player).characters.current`. RPG lookup errors pause the profile and log one warning. Without Mine and Slash, the standalone profile ignores level gates. [ExileCombat](src/main/java/art/arcane/witchery/integration/ExileCombat.java) adapts focus hits separately. |
| Optional overlay | [Pack files](pack/cte2-2.1.4/config) | The Sleeping Bell links eight FTB Quests to the eight seal advancements. Open Loader supplies three Mine and Slash dimension records and a Better Combat dagger moveset for the Arthana. |

## Save and balance boundaries

- Forge player persistent data under `PlayerPersisted.WitcheryChronicleV1` contains `local` or `slot_<number>`. Each has its own path, training, bond counts, watch, victories, recovery timers and seal count. New keys are `branch_<PATH>`, `vow_<PATH>`, `patrols`, `patrolDay`, `bossDay` and `focusAfter`. Absent values leave choices open and patrols off. Keep names stable and leave the persistent root at V1. A fresh key or an ordinal-based migration would risk losing existing profiles. Do not rename the path or species enum constants or reorder the chapters without a migration. The game clock governs cooldowns. The Overworld daylight clock governs event windows.
- Reusing a deleted Mine and Slash slot reuses the stored profile. Base Witchery vampirism, lycanthropy, familiar binding and physical inventory remain governed by their original systems. The new character separation covers the Chronicle fields only.
- Vanilla advancements and FTB teams can outlive an RPG slot change. The grimoire is authoritative. FTB has no additional rewards. Do not infer character progress from a completed team task.
- The [Craft to Exile 2 v2.1.4 client export](https://www.curseforge.com/minecraft/modpacks/craft-to-exile-2/files/8853074) pins Forge 47.4.23 and Mine and Slash 6.4.13 (file 8852784). Its compatibility preset is `ORIGINAL_MODE` with `DAMAGE_OVERRIDE`. Focus casts use `StatScaling.NORMAL.scale(base, level)` at levels 1–100 and `EventBuilder.ofDamage` with a staff hit, INT and Shadow, Fire or Cold. No second vanilla hit is sent after an API failure. Gear effects are provided by Witchery. The mod leaves global XP, loot multipliers, affixes, RPG skill trees and gear-type tables alone. The Arthana moveset alone does not guarantee RPG damage scaling.
- The four server options and rollback steps are in the [guide](docs/CHRONICLE.md#server-settings-and-removal). Existing owners who never open a grimoire retain the base experience apart from the compatibility changes below.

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
python3 tools/pack_chronicle.py --jar build/libs/witchery-1.0.8-chronicle.2.jar --bundle
./gradlew --offline runGameTestServer -x downloadAssets
```

With an empty Gradle cache, first allow dependency resolution and ensure the local Minecraft assets index exists. The headless checks here used the 1.20.1 index and skipped client asset downloads. The optional ZIP is written to `build/distributions/witchery-chronicle-cte2-2.1.4.zip`. It contains only the six configuration files. The optional `--bundle` flag also writes a private test ZIP with that configuration, one locally built JAR under `mods/` and setup instructions. It checks the version and verifies the embedded JAR’s SHA-256. No third-party dependencies or saves are bundled. Use `python3 tools/pack_chronicle.py --check` for a source-only check. Review any data generator diffs for unrelated ordering changes.

### Pack smoke test

With Python 3.11 or newer, pass the directory containing the pack’s `mods`, `config` and `defaultconfigs` folders.

```sh
python3 tools/cte_smoke.py "/path/to/Craft to Exile 2"
```

The runner builds in a disposable directory, selects 14 local mods by ID, reads the pack’s quest settings, chapter groups and combat preset, then applies this fork’s configuration there. It does not modify the instance or copy any save. Use `--offline` once Forge 47.4.23 and its dependencies are cached. The optional `--gradle` argument accepts an absolute Gradle executable path. The scratch project supplies a default mixin reference map so ForgeGradle translates MCA’s production method names during development. The installed JARs stay intact. The pack tests and their direct references to third-party APIs stay outside the normal mod classpath.

The test uses Mine and Slash, its Compatibility add-on, Library of Exile, Dungeon Realm, The Harvest, Ancient Obelisks, Curios, Player Animator, Architectury, MCA, FTB Library, FTB Teams, FTB Quests and Open Loader. It exercises the new chapter in isolation with the pack’s chapter groups. The complete modpack, Better Combat animation and client GUI require separate testing.

### Results for Chronicle 2

- Java 17 compilation, data generation, reobfuscation, pack validation and test ZIP creation succeeded. The only unrelated data output was a property ordering change to Critter Snare, which was left out. All 39 changed JSON resources matched the packaged JAR. The item model parent and texture references resolved against Minecraft 1.20.1. Rendering still needs a client.
- **19 of 19 tests passed on Forge 47.4.23** with the 14 mods above. A development run and a fresh temporary world both passed. Mine and Slash unlocked Hunter on a level change from 9 to 10 without resetting the character. MCA supplied both living resident types. FTB Quests loaded all eight linked tasks. Open Loader and Mine and Slash resolved the three dimension ranges.
- At first, firing immediately after creating an untracked caster and a fresh mob produced computed damage but no health loss. Clearing only the mob’s immunity also failed. Keep the player in the test level and wait for both sides to finish spawn protection and the mob to finish stat setup. The clean test uses the normal production damage path. No immunity override is shipped.
- On that clean run, the Blood Scepter reduced the target’s displayed health from 20 to 15.49, Ash Brand to 16.32 and Hollow Bough to 17.58. The caster was at level 30, 40 or 50 respectively and used a separate husk for each attack. Target rolls and defenses vary, so use these measurements only to confirm that the attacks landed.
- The pack log reported an unavailable client animation layer in Mine and Slash’s PlayerAnimMixin and an unavailable Mojang public key service in the offline environment. Both were nonfatal. Authenticated multiplayer joins, controller navigation and production-client performance remain open.
- The complete Forge 47.4.10 run passed all **746** required tests in 11 minutes 2 seconds, including startup and world saves. The test server uses an in-memory copy of loaded Witchery settings. For the full run, use the following command with about 10 GiB available. A small default game heap previously led to severe slowdown after 650 cases. Run one game server at a time on memory-constrained hosts.

```sh
JAVA_TOOL_OPTIONS="-XX:ActiveProcessorCount=8 -Xmx5300m" ./gradlew --offline --max-workers 3 -Dorg.gradle.jvmargs=-Xmx2g runGameTestServer -x downloadAssets --info
```

## Next playtest

1. Duplicate a real Craft to Exile 2 v2.1.4 instance and test with a fresh world. Compare normal boot and dedicated join with the same Chronicle JAR. Check the six tabs at small GUI scale, gamepad navigation, long labels, cooldown refresh, closing on lag and shift-use. Grimoire content is currently English.
2. Earn the garden seal, die, reconnect and switch slots twice. Confirm the correct active study and cooldown. Compare individual seals against a two-player FTB team. Test deletion and re-creation of a slot separately.
3. Compare a mature crop block break with the pack’s right-click harvest shortcut. Verify no credit on immature crops, canceled rites, passive machines, a dismissed pet or a second player’s familiar. Test positive blood gain and wolf-form kills on real characters.
4. Watch all eight phases, skip one night, relog mid-challenge, move between the Nether and Overworld and repeat with night events disabled. Compare combat pacing and actual mob levels in Dream, Mirror and Torment against adjacent pack content. Test Arthana attacks, brews and curses against scaled enemies.
5. Summon each charm animal, sit and dye it, bind it and recall it. Check the Raven and Imp in flight, the Snake’s coil and the Wolf’s stride. Compare both rank-3 vows with and without the owner’s pet in range. Check both cooldowns after paid retraining.
6. Invite a patrol in a field. Try all three boss fights from Nights pages 3–5. Check the boss bar, the half-health transition, attribution on a pet kill, and distance, dawn, logout and slot-change cleanup. Compare full sets against two mixed pairs. Try a focus beside a wall and against a passive mob. Measure time to kill at levels 30, 50 and 80 before tuning.
7. Profile the Dream and long owl flights on the intended hardware. Keep independent rights and distribution review separate from repository access.
