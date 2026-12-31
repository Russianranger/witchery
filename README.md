# Witchery Standalone • Minecraft 1.21.1 preview

Use **Forge 52.1.2 and Java 21 with a new instance and a fresh world**. This branch is a playable first migration of selected systems. It cannot open a Witchery 1.20.1 save safely. It has its own character data and no pack dependencies.

The full editions remain on [standalone 1.20.1](https://github.com/Russianranger/witchery/tree/feature/standalone-witchery) and [Craft to Exile 2](https://github.com/Russianranger/witchery/tree/feature/supernatural-progression). The historical guides under docs describe the 1.20.1 game.

## First session

All 37 recipes are shapeless. Use the recipe files in [the native data folder](src/forge121/resources/data/witchery/recipe) for exact materials. Play in survival.

1. Combine a book, ink sac, feather and wheat seeds. Use the Field Grimoire to see progress in chat and cast your path gift. Crouch-use to change study. Use the book on your own tame companion to bind it. Stay within twelve blocks to raise trust.
2. Craft a Covenant Hearth from bricks, a campfire, an oak log and wheat. Use the book on the Hearth. Within 32 blocks harvest mature crops, hunt hostiles or protect a zombie villager three times. Return to the same Hearth before dawn with your opposite hand empty for one Lucid Thread.
3. At rank three, put a feather or flint in the opposite hand and use the book on the Hearth to choose a branch. Each change consumes the offering. Training thresholds and recovery use the shared six-rank rules. The preview uses a different training action for several paths. For example Vampire trains on night kills and Dream Walker trains on safe overnight sleep.
4. Craft Rimeglass from packed ice, a glass bottle and nether wart. Use it directly on a zombie villager or drawing skeleton. Use the book on a Spirit Well with packed ice in your other hand for Still Hour. Crouch during the next rescue. The Well also trades a feather and dream memory for a route clue.
5. Use the book at a Soul Forge with a Bark Graft. Stand still to fill the shield before the next graft. At tier five crouch-use the book to switch recovery styles. Use it at Gravewatch with amethyst to bank power and Lucid Thread for an upgrade. This ward only defends its nearby keeper. Redstone pauses firing.
6. Leave three blocks of clear space over a Mirror Nexus. Use the book with an empty opposite hand to inspect the choices. Thread and diamond choose different champions. Crouching with thread and a clue reveals a third. Win three consecutive stages against timed, affixed husks in the Overworld. Craft a Glass Heart, hold it in your off hand and use the book to protect yourself and heal a nearby companion.
7. Make an Enchanted Broom or Mystic Branch and its matching Broom Bench or Wand Table. Hold the tool and use the station with a component in the opposite hand. An exchange returns the old part. Offer one Lucid Thread and then one Prism Shard to unlock the second and third sockets. Each tool has twelve parts. The broom gives directional loft and a safe glide. The wand targets visible hostiles. Crouch for special actions such as Balm healing, Lodestone gathering, a sideways Crab boost or Mirror reverse aim.

## Coverage and limits

The preview uses seven stations, seven active studies, fourteen branches, owned pets, 24 fittings, field rescues and a three-stage outdoor circuit. Version-specific adapters use Forge 52 events and the native item components. Trial affixes, travel, training, ingredients and spell delivery have deliberately simplified preview rules.

The full dimensions, legacy creatures and bosses, Witchery spell and brew engines, transformations, full talent menus, original grimoire UI, coven workers, bound host and reliquaries, full ritual system, accessories and third-party integrations are still migration work. No save conversion is provided. The preview does not require or support Craft to Exile 2.

## Build and test

Run the Gradle wrapper with a Java 21 JDK. The test server checks path ranks, hazard rules, a local order, ward costs and component exchanges. Use a separate client for visual checks.

```sh
./gradlew clean jar
./gradlew runGameTestServer
./gradlew runClient
```

See [the engineering handoff](HANDOFF.md) for the migration boundary.
