# Witchery 1.21.1 migration handoff

[Illustrated Chronicle 10 guide](docs/Witchery-Chronicle-10-Guide.pdf) · Read pages 24–25 for the Forge 52 controls. Use a fresh world.

31 December 2026 • Forge 52.1.2 • Java 21 • 1.1.0-standalone.10-preview.1

The mod ID stays witchery. This branch uses the native Forge 52 project in src/forge121. The sibling 1.20.1 standalone reference sources are kept for migration. Gradle explicitly selects ChronicleRules, FieldRules and RouteRules alongside the native adapters. It also selects the reviewed workshop, station and item models. Forge uses official mappings at runtime here.

* NativeWitchery owns registration, grimoire, clone and Rimeglass interactions.
* NativeJournal owns training, pet bonds, field work, ward recovery and station dispatch.
* NativeTrials owns the paid Gravewatch and temporary outdoor champions. A player has a single ward anchor and one paid trial at a time.
* NativeWorkshop uses CustomData.update on the actual tool. IDs are stored as stable names. All twenty-four fittings have recipes.
* NativeTalents handles paid choices at ranks three through six. NativeArt and NativeBranch derive from the standalone source. After merging run python3 tools/port_talents.py, review the diff, then run python3 tools/port_talents.py --check. The adapter omits legacy passive perks and filters allied and protected targets.
* NativeHost implements one bound wither skeleton per keeper. The player stores a single entity snapshot, not the stack. A replacement key invalidates the old UUID. Rejoin reattaches goals. NativePatrons implements five paid boons and the three-debt limit.
* NativeTests runs in the Forge GameTest world. Six required tests passed. The station drop tables and 39 shapeless recipes are under the 1.21.1 singular data paths. Further verification should cover a live client, a server restart while a sentry is unloaded, death, a second player and multiple dimensions. Preserve the witchery batch name so the test namespace filter includes the tests.

Continue merging the standalone branch into this branch after shared changes. Preserve build.gradle, settings.gradle, gradle.properties, README.md, HANDOFF.md and native assets from this branch. Run tools/verify_editions.py against all three worktrees. Keep the pack API and map event isolated on the pack branch.

The initial unadapted 1.20.1 source set produced 3,050 compiler errors with the Forge 52 development mappings. That number includes cascading errors. For the next slices, migrate typed item and entity persistence and registry references, then recipes and data generation, world registries, rites and brewing, entity AI and renderer registration, network payloads, screens and integrations. Port each corresponding test with the feature. Never register an inert substitute under a legacy block or item ID to make an old world load.

For the retained 1.20.1 architecture and expectations consult the standalone branch. Its packaging tool and integration tests apply to the 1.20.1 source tree only. After Java 21 testing run python3 tools/pack_preview.py --jar build/libs/witchery-1.1.0-standalone.10-preview.1.jar to build the test archive and its recipe list.
