# Witchery Standalone • Minecraft 1.21.1 preview

**1.1.0-standalone.12-preview.1** · [Chronicle 12 changes and save notes](docs/CHRONICLE-12.md)

Use the Field Grimoire with paper or carry it and run `/witcherypaths`. Each school has five objectives and an automatic reward. Keep this preview on a fresh 1.21.1 world.

[Illustrated Chronicle 12 field guide](docs/Witchery-Chronicle-12-Field-Guide.pdf) · Pages 24–25 and 40 cover Forge 52. Use a fresh world.

**1.1.0-standalone.11-preview.1** adds [Greater paths and wandcraft](docs/GREATER-PATHS.md). Use the Field Grimoire with paper in your other hand or carry the book and type `/witcherypaths`. Your training opens fourteen branches, each with its own trial. The 21 new fittings work alongside the original 24 broom and wand parts.

Use **Forge 52.1.2 and Java 21 with a new instance and a fresh world**. This branch is a playable first migration of selected systems. It cannot open a Witchery 1.20.1 save safely. It has its own character data and no pack dependencies.

The full editions remain on [standalone 1.20.1](https://github.com/Russianranger/witchery/tree/feature/standalone-witchery) and [Craft to Exile 2](https://github.com/Russianranger/witchery/tree/feature/supernatural-progression). The historical guides under docs describe the 1.20.1 game.

## First session

All 60 recipes are shapeless. Use the recipe files in [the native data folder](src/forge121/resources/data/witchery/recipe) for exact materials. Play in survival.

1. Combine a book, ink sac, feather and wheat seeds. Use the Field Grimoire to see progress in chat and cast your path gift. Crouch-use to change study. Use the book on your own tame companion to bind it. Stay within twelve blocks to raise trust.
2. Craft a Covenant Hearth from bricks, a campfire, an oak log and wheat. Use the book on the Hearth. Within 32 blocks harvest mature crops, hunt hostiles or protect a zombie villager three times. Return to the same Hearth before dawn with your opposite hand empty for one Lucid Thread.
3. At each of ranks three through six put a feather or flint in the opposite hand and use the book on the Hearth to choose a branch, vow, technique and mastery in that order. Read the book for the two alternatives. Crouch with one amethyst shard there to undo the last choice. Each decision consumes its offering. Training thresholds and recovery use the shared six-rank rules. The preview uses a different training action for several paths. For example Vampire trains on night kills and Dream Walker trains on safe overnight sleep.
4. Craft Rimeglass from packed ice, a glass bottle and nether wart. Use it directly on a zombie villager or drawing skeleton. Use the book on a Spirit Well with packed ice in your other hand for Still Hour. Crouch during the next rescue. The Well also trades a feather and dream memory for a route clue.
5. Use the book at a Soul Forge with a Bark Graft. Stand still to fill the shield before the next graft. At tier five crouch-use the book to switch recovery styles. Use it at Gravewatch with amethyst to bank power and Lucid Thread for an upgrade. This ward only defends its nearby keeper. Redstone pauses firing.
6. Leave three blocks of clear space over a Mirror Nexus. Use the book with an empty opposite hand to inspect the choices. Thread and diamond choose different champions. Crouching with thread and a clue reveals a third. Win three consecutive stages against timed, affixed husks in the Overworld. Craft a Glass Heart, hold it in your off hand and use the book to protect yourself and heal a nearby companion.
7. Make an Enchanted Broom or Mystic Branch and its matching Broom Bench or Wand Table. Hold the tool and use the station with a component in the opposite hand. An exchange returns the old part. Offer one Lucid Thread and then one Prism Shard to unlock the second and third sockets. Choose among 12 broom and 33 wand parts. With two open sockets, you can use a core or a tip alongside the grip. At three sockets you can use both. Use paper opposite a wand for a school core, or a feather for a school tip. The broom gives directional loft and a safe glide. The wand targets visible hostiles. Crouch for special actions such as Balm healing, Lodestone gathering, a sideways Crab boost or Mirror reverse aim.

## Coverage and limits

The preview uses eight stations, seven active studies, fourteen branches, all 28 active techniques, both vows and masteries, owned pets, 45 fittings, field rescues and a three-stage outdoor circuit. Version-specific adapters use Forge 52 events and the native item components. Trial affixes, travel, training, ingredients and spell delivery have deliberately simplified preview rules.

The full dimensions, legacy creatures and bosses, Witchery spell and brew engines, transformations, full talent menus, original grimoire UI, coven workers, full bound formations and saved-world reliquary ledger, full ritual system, accessories and third-party integrations are still migration work. No save conversion is provided. The preview does not require or support Craft to Exile 2.

## Sentries and patrons

* Craft a Soul Reliquary with a bone, ender pearl, gold ingot and soul sand. Study Necromancer and take one bone block and one Lucid Thread to the Soul Forge at night. Use your book with a blank reliquary opposite. Use the filled item on top of a solid block with three clear, dry blocks above it. Crouch-use a blank on your own free sentry to store it. Casting your Necromancer gift heals a deployed sentry within sixteen blocks. Keep it nearby to train from its kills. Champions require a personal kill.
* Each keeper can deploy one sentry. An active Necromancer can raise a second as a sealed reserve for Pallbearer. The player record holds a packed skeleton, including its identity and health. The item is a key. Using another blank at the Soul Forge replaces a missing filled key and expires the old one. For a lost deployed sentry, crouch with coal opposite the book at the Forge to release it permanently. This works even when its chunk is unloaded.
* Build a Binding Chamber with chain, obsidian, a gold ingot and Lucid Thread. Use the book there with two blaze powders, soul sand, lapis, gold ingots or ghast tears. The five pledges grant fire resistance, regeneration, night vision, luck or strength respectively. Use an empty opposite hand to invoke for one minute, up to three unpaid debts. A matching offering or a successful Hearth order clears one debt. Clear the debt and let your boon expire before changing patrons.

The active techniques share spell bodies with standalone, with native target and companion checks. Some passive perks require systems that have yet to migrate. Use the preview controls in this README.

## Build and test

Run the Gradle wrapper with a Java 21 JDK. The test server checks path ranks, all technique pairs, retraining, hazard rules, a local order, ward costs, component exchanges, a paid pledge and sentry storage. Use a separate client for visual checks.

```sh
./gradlew clean jar
./gradlew runGameTestServer
./gradlew runClient
```

See [the engineering handoff](HANDOFF.md) for the migration boundary.
