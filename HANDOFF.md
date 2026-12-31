# Witchery 1.21.1 migration handoff

[Chronicle 11 player guide](docs/Witchery-Chronicle-11-Field-Guide.pdf) · [Quick reference](docs/GREATER-PATHS.md) · 31 December 2026

## Chronicle 11 development notes

Keep the earlier training and Talents data. Greater paths reads the same six ranks and stores choices separately on the character. Only one physical oath can accompany the active study. Field trials gate the last pair. Releasing a tier removes subsequent choices while retaining progress. All editions support `/witcherypaths` with the book.

* Oath holds names, tiers, ancestry and help for 14 opening techniques, 14 branches, 84 higher choices and 21 fittings. OathBook owns choice validity, proof and confirmed reversal. OathField handles fittings, companions and targets. OathPlay resolves the branch actions, timed effects, damage and kill responses. OathHooks connects them to Forge. Keep the server as the authority for costs, inventory, aim, ownership and character slot.
* Keep platform differences in the bridge and the native adapters. The native project compiles the shared Oath sources. The old 1.20.1 tree remains source material on that branch. Protocol 113 is for the pack and 113S is for standalone 1.20.1. Equip identical builds on both sides.
* Keep the death and healing hooks narrow. Food, instant potions, Wither and ordinary friendly heals have different rules. Check Mine and Slash against the live health delta. Test storage with a blocked floor, an occupied tile, a clear tile, stale claims, original wounds and equipment. Use a fresh fixture so old test mobs cannot occupy landing spaces.
* The design uses local effects. Archlich casts from a servant and can hide briefly at its position. Eclipse shelters an area from sunlight. Court roles use timed services. Oracle can reserve a change to a future trial. There is no direct servant camera, permanent settlement simulation or server-wide change of time.

### Validation for this build

The Forge 52.1.2 preview built on Java 21. All nine native server tests passed. Check `python3 tools/port_talents.py --check` and `python3 tools/pack_preview.py --jar <native-jar>` for legacy talent alignment and the 60 native recipes. Test the selected adaptations on pages 24, 25 and 40. Do not point the native edition at a 1.20.1 save.

Client interaction, a complete pack playthrough, every combination of talents, upgrades of real saves and multiplayer balance remain open. Check grimoire pagination and fitting removal, an interrupted cast on a second wand, rejoining with a stored veteran, a character switch during a contract, a second player entering a ward and the fatal safeguard cooldown after a dimension change. Use a backed-up copy for 1.20.1. Always give the preview a fresh world.

31 December 2026 • Forge 52.1.2 • Java 21 • 1.1.0-standalone.11-preview.1

The mod ID stays witchery. This branch uses the native Forge 52 project in src/forge121. The sibling 1.20.1 standalone reference sources are kept for migration. Gradle explicitly selects ChronicleRules, FieldRules, RouteRules and the shared Oath classes alongside the native adapters. It also selects the reviewed workshop, station and item models. Forge uses official mappings at runtime here.

* NativeWitchery owns registration, grimoire, clone and Rimeglass interactions.
* NativeJournal owns training, pet bonds, field work, ward recovery and station dispatch.
* NativeTrials owns the paid Gravewatch and temporary outdoor champions. A player has a single ward anchor and one paid trial at a time.
* NativeWorkshop uses CustomData.update on the actual tool. IDs are stored as stable names. All 45 fittings have recipes.
* NativeTalents handles paid choices at ranks three through six. NativeArt and NativeBranch derive from the standalone source. After merging run python3 tools/port_talents.py, review the diff, then run python3 tools/port_talents.py --check. The adapter omits legacy passive perks and filters allied and protected targets.
* NativeHost implements one deployed wither skeleton plus one sealed reserve per keeper. The player stores a single entity snapshot. A replacement key invalidates the old UUID. Rejoin reattaches goals. NativePatrons implements five paid boons and the three-debt limit.
* NativeTests runs in the Forge GameTest world. Nine required tests passed. The station drop tables and 60 shapeless recipes are under the 1.21.1 singular data paths. Further verification should cover a live client, a server restart while a sentry is unloaded, death, a second player and multiple dimensions. Preserve the witchery batch name so the test namespace filter includes the tests.

Continue merging the standalone branch into this branch after shared changes. Preserve build.gradle, settings.gradle, gradle.properties, README.md, HANDOFF.md and native assets from this branch. Run tools/verify_editions.py against all three worktrees. Keep the pack API and map event isolated on the pack branch.

The initial unadapted 1.20.1 source set produced 3,050 compiler errors with the Forge 52 development mappings. That number includes cascading errors. For the next slices, migrate typed item and entity persistence and registry references, then recipes and data generation, world registries, rites and brewing, entity AI and renderer registration, network payloads, screens and integrations. Port each corresponding test with the feature. Never register an inert substitute under a legacy block or item ID to make an old world load.

For the retained 1.20.1 architecture and expectations consult the standalone branch. Its packaging tool and integration tests apply to the 1.20.1 source tree only. After Java 21 testing run python3 tools/pack_preview.py --jar build/libs/witchery-1.1.0-standalone.11-preview.1.jar to build the test archive and its recipe list.
