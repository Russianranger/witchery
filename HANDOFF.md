# Witchery 1.21.1 migration handoff

## Chronicle 12 • Consistency pass • 31 December 2026

[Returning player guide](docs/CHRONICLE-12.md) · [Greater paths](docs/GREATER-PATHS.md)

### Changes worth preserving

- One character can carry one physical oath while training a profession. Release only clears the body at rank three. Temporary minions, reserved mirror rewards, watches, patron obligations and returning nightmares have explicit ownership or settlement checks.
- Keep the integer `sanctuary` for Spirit progression. The timed garden effect uses `oathSanctuary`. The wolf’s `oathDenPos` and `oathDenDim` are separate from the legacy den. The first-open migration distinguishes NBT types and preserves a valid body. A previously overwritten permanent tier or dimension can only be recovered from intact data, such as a backup.
- The journal contains 238 existing goals and 35 new goals. The 1.20.1 page sizes including claims are 253 and 42 rows. Keep the 256-row network limit. New FTB chapters follow the original 17. Their order determines their IDs. The two full editions use protocols 114 and 114S respectively.
- The two full editions have 86 Seven Paths pages. Pages 75–86 are appended. Circle Magic covers all 97 recipes with the original 88 grouped pages, the introduction and the new reliquary entry. The preview uses the native greater-paths controls and automatic mastery rewards.
- On 1.20.1, the infernal hand, Imperio and grave infusion check for an existing owner. Trusted restore and deployment still preserve ownership. Keep those routes separate.

### Reproduce the checks

1. Run `python3 tools/verify_editions.py PACK STANDALONE NATIVE` with all three checkouts. Run `python3 tools/pack_chronicle.py --check` in each full edition and `python3 tools/port_talents.py --check` on the preview.
2. In the full standalone checkout, run `./gradlew compileClientTestJava runGameTestServer -PwitcheryGameTestGroup=world -x downloadAssets`. Repeat with `actors` and `brews` for separate test worlds. Keep memory-intensive servers separate on smaller machines.
3. In the pack checkout, run `python3 tools/cte_smoke.py /path/to/instance` on a copy of Craft to Exile 2 v2.1.4 with its original configuration. This uses 16 selected mods, including FTB Quests and Mine and Slash. The test project can use the instance’s Sophisticated Core configuration.
4. Build each full edition with `./gradlew jar reobfJar` on Java 17. Build the native preview with `./gradlew jar runGameTestServer -x downloadAssets` on Java 21. Use `python3 tools/check_content.py PATH_TO_JAR` on the actual JARs to check JSON keys, supported recipe signatures and model dependencies.
5. Bundle the full editions with `python3 tools/pack_chronicle.py --bundle --jar PATH_TO_JAR` and the preview with `python3 tools/pack_preview.py --jar PATH_TO_JAR`.

### Verification and limits

The full 1.20.1 standalone server passed 834 required checks, split across 342 world, 243 actor and 249 brewing and migration tests. The Craft to Exile 2 fixture passed 108 tests. The native preview passed 10. These counts include overlapping cases across editions. Both full editions compiled client checks and produced reobfuscated JARs. The pack test logs include a Mine and Slash client-only animation mixin warning on the dedicated server.

The server tests now keep the shockwave inside the test arena and use the original truncation rule. They clear the swarm’s spawn columns, wait for the spectral group to become visible to the target selector, and measure ten actual flight ticks for the imported guide spirit. The Circle Magic check still checks the original positions and now verifies the added reliquary instructions. The FTB test visits all 22 journal chapters. The 17 pre-existing quest files were checked against the previous branch heads and remained byte-for-byte identical.

The resource check covers 524 recipes and 1,211 models and blockstates in each full edition, plus 60 recipes and 85 models and blockstates in the preview. It checks exact recipe inputs where the matcher is understood. Dynamic tags and arbitrary mod recipes can change the result in a particular installation.

For a manual acceptance pass, use a backup before upgrading. Verify a real older save with a permanent Spirit upgrade and two dens, turn to page 75 of The Seven Paths, cast each fitting in a live client, then check team quest history after switching characters. The preview requires a fresh world. No graphical client, production save or complete modpack playthrough was used in the server checks.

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
