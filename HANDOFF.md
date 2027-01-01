# Witchery Chronicle development handoff

## Exile bridge • 1 January 2027

Craft to Exile 2 edition only. [Player notes](docs/CHRONICLE.md#witcherys-numbers-inside-mine-and-slash)

### Changes worth preserving

- Mine and Slash settles an RPG total on the damage source and writes it over the Forge event at the very end. A rule that only calls `event.setAmount` is undone. Use `ExileHealth.wound` to read the real cost of a hit and `ExileHealth.settle` to change it.
- When a player is behind the damage, call `ExileCombat.hurt` instead of `target.hurt`. Monsters, hazards and hits without a cause keep their ordinary source, because the pack already scales those. `ExileCombat.claim` and `ExileCombat.blast` carry ordinary projectiles and explosions over.
- Use `ExileHealth.restore` to heal a player and `ExileEffects.add` for every potion effect that Witchery grants. Six effects have an RPG half in `data/witchery/mmorpg_exile_effect`. The potion stays as the clock, so cures and every `hasEffect` check still work.
- `ExileBonds.owner` answers who stands behind a raised, bound or summoned creature. Three optional mixins ask it on behalf of area skills, mercenaries and maps. Kills are filed under the owner, as the pack does for mercenaries.
- `ExileBosses.match` runs after a called boss has joined the level. Before that, the pack overwrites the level.
- `ExilePack` is the only class with typed calls into Mine and Slash 6.4. Nothing may touch it unless the mod is installed, and callers catch `LinkageError`.
- Krypton Reforged and Radium replace `ChunkMap.move`. `ScryingChunkMapMixin` now applies after them with optional redirects. Without that, the complete 2.1.4 pack stops while it loads the world.

### Left alone on purpose

Bark Belt, immunities, roots, transformation gear, brooms, homestead, jobs, focus base damage, poison and wither. Patrols and the original Witchery bosses still take the level of the ground.

### Checks

A scripted character ran the same trial on the complete Craft to Exile 2 2.1.4 server pack (344 mods, Forge 47.4.23), once with the previous build and once with this one. It wore rolled epic gear without gems or talents, hit fresh monsters of its own level, then opened a real map and repeated the main cases inside.

| Level 50 character, 1,166 health, 126 weapon damage | Before | After |
| --- | ---: | ---: |
| Crucio with the wand in hand, monster has 2,187 health | 6 | 35 |
| Avada Kedavra, same monster | 392 | 1,785 |
| Undead harming splash, same monster | 16 | 86 |
| 5 points of healing | +5 | +292 |
| Blow taken with Resistance III | 215 | 161 |
| Blow taken from a monster with Weakness I | 0 | 182 |
| Sword hit with Strength III, 168 to 177 without | 184 | 268 |
| Shield from Absorption II | 0 | 317 |
| Hellish aura for 5 seconds with the sword in hand | 560 | 43 |
| Monster’s loss per blow against a level II reflect brew | 404 | 10 |
| My Fire Nova on my own servant | 177 | 0 |
| Three servants against five monsters in a map, 40 seconds | 0 kills | 4 kills, 684 XP |
| Red Countess, listed 30, called at level 30 | level 15 | level 30 |
| Legend, listed 80, called at level 97 | level 70 | level 97 |

The aura used to land as a full weapon swing on every pulse, and a reflect brew sent back the whole blow. Both were accidents of the pack’s conversion.

The level 85 trial agreed on every rule. Healing returned the same shares, servants fought and paid inside the map, and bosses matched the character.

All 834 server tests of this repository passed without the pack: 342 world, 243 actor and 249 brewing and migration. Three that wait for chunk loading or config reloads failed once each on a two-core machine and passed when repeated. The 16-mod pack fixture passed 109 of 109, including the new `witcheryNumbersReachTheRpg`. It ran on Forge 47.4.10, because the 47.4.23 build files could not be downloaded that day.

### Open points

- No graphical client was used. The six effect icons and names have not been seen in the game.
- Witchery hits stay small next to a real weapon. A focus cast takes about 3% of a common monster at level 50. Its base damage is unchanged.
- Called bosses strike as hard as an ordinary monster of their level, 323 a blow at level 50, because the pack ignores ordinary attack damage. Only their health sets them apart.
- Called bosses still roll an ordinary monster rarity, so the same boss can have two or three times the health on another night.
- The standalone and 1.21.1 branches need slim versions of these classes before the Chronicle sources can be shared again: `ExileHealth.restore` returns false, `wound` and `settle` use the event amount, `ExileEffects.add` is `addEffect`, `ExileBosses.match` does nothing. Until then `tools/verify_editions.py` reports the changed files.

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

The focused CTE2 v2.1.4 fixture on Forge 47.4.23 and Java 17 passed 100 of 100 required server tests. It loaded 16 selected integrations including Mine and Slash, MCA and FTB Quests. The log reported 17 chapters and 274 quests. Verify the overlay and bundle with `python3 tools/pack_chronicle.py --bundle --jar <pack-jar>` on the pack branch. Keep the additional test mods and fixture mapping file out of the release jar.

For standalone use Java 17, Forge 47.4.10 and `./gradlew -PwitcheryGameTestGroup=chronicle runGameTestServer jar reobfJar`. Use `tools/verify_editions.py` with pack, standalone and preview roots in that order. The source checks cover the shared progression, 238 field notes and 60 native recipes.

Client interaction, a complete pack playthrough, every combination of talents, upgrades of real saves and multiplayer balance remain open. Check grimoire pagination and fitting removal, an interrupted cast on a second wand, rejoining with a stored veteran, a character switch during a contract, a second player entering a ward and the fatal safeguard cooldown after a dimension change. Use a backed-up copy for 1.20.1. Always give the preview a fresh world.

**Chronicle 10** adds [At the Crossroads](docs/CROSSROADS.md). Open Field Grimoire → Ledger → Local affairs to begin. The new chapter covers field uses for Rimeglass, commissions, spirit clues, upgraded companions and the revised defence rules.

Updated 31 December 2026 · [Player guide](docs/CHRONICLE.md) · [Glass and Ash](docs/GLASS.md) · [Field ledger](docs/LEDGER.md) · [Flight, fieldwork and spirit paths](docs/SKYCRAFT.md) · [Visual talent trees](docs/Witchery-Seven-Paths-Guide.pdf)

## Start here

**Chronicle 11** targets Craft to Exile 2 v2.1.4 on Minecraft 1.20.1, Forge 47.4.23 and Java 17. Use the [optional configuration](pack/cte2-2.1.4/config) on both sides for the 17 Witchery chapters and OpenLoader integration. Preserve your existing config. Select a Mine and Slash character and confirm the slot and level in the grimoire. In the pack, **U → Development** opens the quest chapters with default bindings.

| Edition | Branch | Version | Network channel |
| --- | --- | --- | --- |
| Craft to Exile 2 | `feature/supernatural-progression` | `1.1.0-chronicle.11` | 113 |
| Standalone | `feature/standalone-witchery` | `1.1.0-standalone.11` | 113S |

These are private test builds. Keep the client and server on one matching edition. Back up the complete instance and world. Replace the old JAR and start with a fresh survival world. Never load both editions together. To roll back an upgraded save, restore the full backup. The two profiles do not migrate into one another.

Combine a book, ink sac, feather and wheat seeds. Open **Field Grimoire → Ledger**. Test the first shift in the [field ledger](docs/LEDGER.md#your-first-shift), including a pause with redstone. Open Field notes and search for **Reward** to see chapter progress. For the campaign, break three mature witch crops and seal the first Journey page. Nights and hostile patrols require separate consent. Replace the seeds with an amethyst shard to make **Witchcraft: The Seven Paths**. The original bookmarks remain valid. The new material starts on page 68 and ends on page 74.

## Historical checks for Chronicle 10

Start with [the field guide](docs/CROSSROADS.md). The native [1.21.1 preview](https://github.com/Russianranger/witchery/tree/feature/standalone-1.21.1) has separate controls and no save conversion. Keep the three branches moving in order. Review shared gameplay on the pack branch, merge those changes into standalone while retaining the local profile and its build, then merge standalone into the preview while retaining Forge 52 and its adapters. Run tools/verify_editions.py across the worktrees and tools/port_talents.py --check on the preview. These checks run locally.

* Forge 47.4.10 standalone passed all 78 Chronicle tests plus eleven selected legacy tests including Erosion, Grave, Torment, spectres, vampire forms, bat and demon. The pursuit test now starts past the vanilla first-twenty-ticks melee guard. The original damage and targeting expectations remain intact.
* In a Forge 47.4.23 fixture with 16 mods from the 2.1.4 export, 92 required Chronicle and compatibility tests passed. The reobfuscated jars were produced with local Gradle dependency caches. Dedicated test servers do not validate client rendering, full pack startup or upgrades of an old save.
* Eight vanilla-specific assertions failed in a separate initial run under RPG rules, including the one-damage mortal fist assumption. Keep those precise assertions for standalone. The pack suite instead exercises actual MCA patients and checks actor health after RPG spawn protection, the attacking entity, Banshee and Lord damage bounds and the Grave infusion. Test vampire ranks on real Mine and Slash builds in the full pack. The two suites have different scopes.
* The map test handles constructed full-clear events with profile credit. Play a live Dungeon Realm with a second person next. Verify changing character, a dead participant, shared FTB history, a claimed settlement and a reloaded sentry. Try an interrupted Dream journey with a full inventory. Check paired brew hints in JEI and Jade labels with the actual client.

## Chronicle 9 release notes

Start with the [Glass and Ash guide](docs/GLASS.md). Bring pumpkin pie, an amethyst shard, honeycomb and packed ice. After the Rite of the Crystal Ball, use a Field Grimoire on the ball at night in the Overworld. Invite Baba Yaga with 500 altar power and offer each reagent by hand. The three lessons open different ways to prepare for Leonard. Defeating him supplies the first urn. A second urn and a linked Binding Chamber make the Kindred pact possible.

### Where to make changes

| System | Implementation and rules |
| --- | --- |
| Divination | CrystalBallBlock opens the book at the ball. Divination checks the active profile, range, loaded dimension, permissions, redstone, reagents, charge and recovery on the server. A rejected guest spawn returns the offering and power. Normal readings, taglocks and waystones retain their existing controls. |
| Baba Yaga | An invited guest is peaceful, lasts up to 90 seconds and only teaches her inviter’s current character. She grants no boss spoils. A friendly original visitor can also teach. Hostile briars give time to move and can be countered with Seer’s Eye or Wax Seal. |
| Brews and Leonard | BrewMixture and OracleBrew implement three pairs of cauldron effects. A fermented spider eye goes before the reagent. Leonard saves his tithe and shield timer. A Rimeglass splash or a single vision opens a six-second window for all players. An unused Wax Seal absorbs one curse. |
| Urn | LeonardsUrnMenu checks the locked stack and well capacity. The selected well travels on the item. Quick casts and the original gestures go through SymbolSpell. UrnArts applies Needle, Shelter, Cadence or Kindred only if learned. A paid cast advances a combination. Switching disciplines clears it. |
| Profiles | Lessons, urn disciplines, invitations, preparation timers, notes and rewards follow the character. The original fortune-telling skill and the pending prediction remain player-wide. Existing effects follow the usual Minecraft entity rules. Team quest credit never grants a lesson or a second prize. |
| Homestead | StationBlock caches rotated collision shapes. Twelve linked stations and two benches have individual models. Gravewatch mirrors its saved ward into its block state, including on the first tick after loading an old tower. Keep existing ward ordinals stable. |

The catalogue now contains 214 field notes in 14 chapters. The optional Craft to Exile 2 overlay has 250 quests in 16 chapters including the Journey and talent trees. The extra 15 goals use the last chapter. Preserve the ordering and IDs of existing chapters. The standalone ZIP has no pack configuration.

### Build and verify

Use Java 17 and Gradle 8.8. Keep the two builds in separate directories. Run the generators without arguments to check the committed resources. Pass `--write` only to regenerate resources after editing the definitions. The bundle checks compare the generated files to the JAR.

```sh
python3 tools/station_models.py
python3 tools/ledger_quests.py
./gradlew --offline -PwitcheryGameTestGroup=chronicle runGameTestServer jar reobfJar compileClientTestJava -x downloadAssets
./gradlew --offline -PwitcheryClientChecks runClient -x downloadAssets
python3 tools/pack_chronicle.py --jar build/libs/witchery-1.1.0-chronicle.9.jar --bundle
```

- Both editions passed 73 of 73 focused GameTests on Forge 47.4.10. The 14 new tests cover cauldron inversion, bottled and splash delivery, shield timing across reloads, ownership, missing supplies, stale selections, paid casts, alternating wells, a linked chamber and station state.
- A separate plain Forge run passed 58 of 58 original tests. It included PredictionSaveTests, LeonardPhaseTests, SymbolSpellTests, CauldronMisfortuneTests, CauldronTargetingTests, PortableBrewSaveTests and the seven older cases below.
- The Craft to Exile 2 v2.1.4 server fixture passed 84 of 84 on Forge 47.4.23. This includes the shared suite and 11 integration checks with 16 selected mods. FTB loaded all 16 chapters and 250 quests. Reproduce this on the pack branch with `python3 tools/cte_smoke.py /path/to/cte-instance --offline`.
- Two Forge development clients on a virtual display checked 742 states, 66 held items, 61 entity and 30 block entity renderers, clothing poses, the 74-page book, journal, server responses and both workshops. A separate local scene provided screenshots of the actual new models and menus.
- Both test ZIPs were checked for a single reobfuscated JAR, matching version, guide files, advancement targets and intact resources. Only the pack archive contains the 21 optional configuration files.

### Compatibility checks to keep separate

- In the selected RPG environment, a plain three-point heal took the test player from four health to twenty. OracleBrew.restore keeps the normal heal event and limits the gain on the new pulses and Leonard’s recovery. The Kindred test checks the amount, alternating wells and the recovery period.
- A separate exploratory run of the wider Forge tests with the pack mods loaded exposed seven failing assertions. All seven also failed in isolation on the previous pack commit `02f533e` with those mods and passed outside the mod set on Forge 47.4.10. They cover acid damage attribution, Grave infusion healing, Torment damage limits, Banshee targeting, grave glyph tracking, bat damage and demon strike range. The exploratory run stopped early. Check these interactions in the complete pack before changing original combat rules.
- Test a backed-up Chronicle 8 save with a linked Hearth and a non-default Gravewatch. Confirm owner, tier, charge and shape after a reload. Try two real players, a character swap during a visit, conflicting claims, a protected area and an interrupted tithe. The complete 407-entry client and long survival campaigns still need playtesting.

| Private build | SHA-256 |
| --- | --- |
| `witchery-1.1.0-chronicle.9.jar` | `6bd71cd39b6aa820daf0d783e80a2d7d32b6c8705d52e2527ce980baf93453e1` |
| `witchery-1.1.0-chronicle.9-cte2-2.1.4-test.zip` | `2ec4e33bf72a7482a36bb8b021589e5e1105863023231f64f79eadc2f95c03ac` |

## Earlier builds

The sections below preserve historical results and checksums. Use the Chronicle 9 instructions above for current testing.

## Chronicle 8 release notes

This build brings the proposed systems together in one milestone. The shared code is in [chronicle](src/main/java/art/arcane/witchery/chronicle). Land shared updates on the pack branch first, then bring them across with the standalone adapters, protocol, guide and packaging intact.

| Area | Where to look and what to preserve |
| --- | --- |
| Journal | Ledger, LedgerScreen and WitcheryNetwork. The server rebuilds available actions for the current book, profile and conditions. The list, search and wheel all use those same actions. Profile state remains under `PlayerPersisted.WitcheryChronicleV1`. |
| Homestead | EstateStation, Homestead and ClanWork. Twelve linked stations, six coven ranks, four doctrines and eight jobs use the base mod’s recruited witches. The roster belongs to the player. Duty, skill, provisions and loyalty live on the current character. Work requires nearby loaded stations and a present keeper. |
| Rituals and combat | RitualStudy estimates offerings and power. RiteHeartBlockEntity still decides whether a rite succeeds. Witchcraft and Threadcraft add lunar and sky seals, greenhouse infusions, monster hexes and personal charms. Ward and WardField change the head on an existing Gravewatch while keeping its investment. Lineages attaches a rechargeable lining to chest armour. |
| Companions | Retinue, CompanionCare, GraveHost and SoulReliquary. Seven familiar species have paired specialties. Ten undead promotions share a local command budget. Service and plating travel with the troop. Recovering a lost seal rotates the valid key and preserves timed expiry. |
| Equipment and labour | Skycraft, WitchBroom, MysticBranchItem and ClanWork add passengers or cargo, charm modes, eight glyph slots, paired signs and nine additional jobs. Flight harvesting uses block-breaking permissions. The foreman charges supplies and keeps its cooldown. |
| Supernatural paths | Lineages and Sanctum cover blood reserves, wolf dens and patron terms. Adventures and Crossroads use standing, opt-in events and temporary sites. The Observatory forecasts the rotation. Hostile champions also need patrol consent. |
| Expeditions | Beyond, DreamBounties, Adventures and NightAdversary cover spirit memories, temporary sanctuary benefits, repeat Mirror circuits, Torment endurance and three legendary fights. Circuits use changing objectives and affixes in a cleared Mirror room. The champions reuse the adversary entity and renderer. Event sites do not generate permanent settlements. |

### Quest maintenance

Both editions ship 199 field notes across 13 new chapters with a once-per-character prize in the Ledger. The optional pack overlay includes those chapters, the eight Journey seals and the 28 talent decisions. FTB observes advancement history, which can be shared by slots or teammates. It does not grant the Ledger rewards. Standalone ships zero overlay files.

Edit [the catalogue](tools/ledger_quests.py), then run `python3 tools/ledger_quests.py --write` and check the resulting diff. Keep existing chapter and goal order stable. FTB IDs use their positions, and a prize key uses the first goal of its chapter. Changing a stored key requires an explicit migration. The packager checks all generated resources, station recipes, models, links and the edition version.

### Local verification

Run Java 17 with Gradle 8.8. The tested builds used separate local work directories and cached ForgeGradle 6.0.54 and MixinGradle 0.7.38. The installable JARs were reobfuscated from the standard projects on Forge 47.4.10. The selected pack integration server used 47.4.23.

```sh
python3 tools/ledger_quests.py
./gradlew --offline -PwitcheryGameTestGroup=chronicle runGameTestServer jar reobfJar compileClientTestJava -x downloadAssets
./gradlew --offline -PwitcheryClientChecks runClient -x downloadAssets
python3 tools/pack_chronicle.py --jar build/libs/witchery-1.1.0-chronicle.8.jar --bundle
```

- Both focused GameTest suites passed 59 of 59. Coverage includes stale profiles, seal costs, chapter prizes, overlapping ritual offerings, redstone pauses, paid shifts, lost reliquaries, stored veterans, armour growth and bounded rewards.
- Both Forge development clients passed the automated journal and workshop checks on a virtual display. The checks exercise the index, filtered notes, wheel selection, server reply, talent reference and both benches. The offline development environment logged icon and account-key warnings.
- On the pack branch, use `python3 tools/cte_smoke.py /path/to/cte-instance --offline` with an installed 2.1.4 copy. The selected 16-mod fixture passed 70 of 70 tests, including the shared tests. FTB loaded 15 chapters and 235 quests. The fixture checks the advancement targets, RPG character isolation, combat, wards and dimensions. It omits the rest of the pack. Mine and Slash logged a missing client-only `PlayerAnimMixin` target on the dedicated test server, which continued to load and run combat tests.
- Still to playtest are the full 407-entry pack client, an upgraded copy of an existing world, two real players with different permissions and long campaigns. Check passenger disconnects, inventory transfers, seal recovery across saves, chapter pacing and endgame damage before publishing.

| Verified private build | SHA-256 |
| --- | --- |
| `witchery-1.1.0-chronicle.8.jar` | `135de697b8660530a719a529f951c77a95efabd2ff5dc94e51bc7f1b505e3aac` |
| `witchery-1.1.0-chronicle.8-cte2-2.1.4-test.zip` | `2e0d783622ac0cb4b2403537392fab5e39389608223900fe0cd911c17359502f` |

## Chronicle 7 workshop

Start with [the illustrated workshop guide](docs/WORKSHOP.md). The reference book appends pages 42–51 after the existing entries. The two recipe advancements open the supply and parts recipes. Existing campaigns and the two edition-specific character adapters are unchanged.

- The new stations are dedicated menus. Only the server commits changes. Both slots hold one item. Each operation checks the table, range, unlocks, input and slot family. The tool stays in slot zero. A displaced part returns to slot one. Closing uses vanilla container cleanup. Components must be plain items. Socket upgrades are permanent and fitted parts are reversible.
- The tool stores stable fitting IDs under `WitcheryWorkshop`. Missing data means a base tool with one free socket. WitchBroom copies one Enchanted Broom into `WorkshopBroom` for entity saves and drop recovery. Its synced dye and name take precedence. An empty-hand sneak interaction returns an unoccupied broom.
- MysticBranchItem reads grip changes when recording motion. SymbolSpell uses the actual casting stack, applies charge changes after Worship, and checks affordability before launch. Dreamer credit uses actual paid cost. Only non-curse bolts receive acceleration and on-hit changes. The projectile retains its tuning until deflected. Direct-action spells and Leonard’s Urn have separate handling.
- The original Hobgoblin remains the worker. Its `WitcheryOrders` record stores customer UUID, trade, up to four orders, ticks, completed goods and four separate training counters. Orders require an adult, a leash and free hands. The regular haul goal yields during active work. No chunk loading, block breaking or server-wide scans are added. Practice belongs to the worker. Tool fittings belong to the item. Customers are keyed by player UUID, independent of RPG slot.
- Use the same edition on both sides. Back up before testing. For rollback, restore the complete earlier instance and world together. Older builds lack the blocks, items, entity data and workshop menus.

### Verification for Chronicle 7

Run the focused group with `./gradlew -PwitcheryGameTestGroup=chronicle runGameTestServer -x downloadAssets`. Run the client checks with `-PwitcheryClientChecks runClient`. The release check is `python3 tools/pack_chronicle.py --jar PATH_TO_REOBF_JAR --bundle`. It also validates all 24 parts, four trades, recipes, models and recipe rewards.

- Forge 47.4.10 standalone passed 42/42 focused tests. The suite exercises every fitting, multiple rejected operations, partial inventory transfers, out-of-range and destroyed stations, item and entity reloads, per-trade training, customer ownership, cancellation, movement, casting, urn supplies and Dreamer repayments.
- On a virtual display the Forge 47.4.10 client opened both stations, fitted a shaft and grip, and checked all 36 workshop models together with older items. The new check rejects empty geometry. The item models now use explicit cuboids with a block parent. This also fixes the older expedition models. A first visual rerun exposed the Comet Core’s missing magma texture. After fixing it, 54 held items, 681 block states, the 51-page guide and both table interactions passed. A second client run switched parts on two fully fitted tools and verified the returned parts. Screenshots are in the guide. Offline sign-in, absent menu art and optional resources produced warnings.
- Builds used Java 17, Gradle 8.8, cached ForgeGradle 6.0.54 and MixinGradle 0.7.38 in disposable projects. The client used an existing local asset index. No world migration, public release or changes to pack quest rewards were performed.
- The Craft to Exile 2 v2.1.4 server fixture with 16 selected mods and Forge 47.4.23 passed 52/52. FTB Quests loaded 36 quests in two chapters. Both editions received the same workshop code.
- The shared development build on plain Forge 47.4.10 passed 69/69. This covered the 42 focused tests plus BroomFlightTests, Hobgoblin haul, mating and spawn tests, SymbolSpellTests, MysticBranchDrawingTests and InfusionChargeTests. An initial flight test missed the Gale cap. The revised test assembles all three builds before mounting and clears a flight lane at height, then checks movement at 1.125 blocks per tick and 1.35 over water. All three environments passed this test without changing the speed formula.
- Data generation reproduced 541 JSON resources. The Critter Snare loot table swapped the order of two property names in its copy-state list. The same two properties are copied. No change to that table was committed. Both reobfuscated JARs were checked against the source resources. The standalone archive contains no pack configuration and the mod classes contain no Mine and Slash API references.

| Private test artifact | SHA-256 |
| --- | --- |
| `witchery-1.0.9-chronicle.7.jar` | `a8e89db7173c764aebad4ec164feddcf3b6246e281ca541c4c2a4f64c33be905` |
| `witchery-1.0.9-standalone.7.jar` | `9f9e0633c804d016b9072d36eeca4ec70615790d5e67d383309bc70e30ff203d` |
| `witchery-1.0.9-chronicle.7-cte2-2.1.4-test.zip` | `c6dcaa3acdb7fa501419fd6c567de7930b7632fa8942e0c457c112d31c069d2a` |
| `witchery-1.0.9-standalone.7-test.zip` | `c1d67236ea627bcd41e867763bb89f71cd8643a1964a26e084df11e707e81cee` |

The full modpack, long-term balance, real multiplayer and pre-existing player saves still need playtesting. Check high-speed chunk streaming with an owl and Soaring, controller gesture comfort, shared-base pickup rules and claim protection on your server before a wider rollout.

## Chronicle 6 implementation

- The Soul Reliquary ritual uses the existing item-rite serializer. A sneaking Necromancer uses the item on a bound undead. Overworld SavedData `witchery_reliquaries` owns the entity snapshot, keeper UUID, character and finite Mortal Coil deadline. The item has a random claim ID and display text. An invalid site leaves a live claim intact. A successful insertion or an expired coil spends it. Losing the item leaves an unclaimed record. Do not delete this file or copy only player data when restoring a world.
- Gravewatch is a ticking block entity. It stores tier, paid power, whether a spirit was supplied, owner and profile. Its normal drop copies only upgrade data. It checks loaded altars, active character, range, line of sight and allies. Redstone pauses it. A comparator returns three per rank. It never forces a chunk.
- DreamBounties starts after the sleeping transfer and pays once after waking inventory restoration. A regular player NBT tag spans logout, distinct from the permanent profile and dream inventory. Four unique objectives pay up to five Lucid Threads per visit.
- MirrorChart adds an opt-in challenge to a cleared Reflection room. The boss persists its room, tier, affixes, challenger, character and deadline. It uses the existing NightAdversary renderer and never changes the exit or nightly budgets. The chart is spent only after successful insertion. The top reward is a Glass Heart. Mirror challenges respect worldEncounters and doMobSpawning.
- BarkBeltItem retains the original five-second surface regeneration and absorption logic. Three graft grades add capacity and a server-only stationary timer per wearer. The timer resets on movement or lost continuity. The equipped stack keeps its existing dye and enchantments.
- Run `./gradlew -PwitcheryGameTestGroup=chronicle runGameTestServer -x downloadAssets` for the focused suite. ExpeditionTests covers both character and entity ownership, finite lifetime, altar payments, ward targeting and loot, graft consumption and motion, dream payout, and a separate mirror dimension with trial loot. Do not run the three memory-intensive clients and servers together on a small host.

## Milestones 1 through 4

1. **Physical familiars.** Craft each of the four new charms, then use the existing binding and calling rites. The [companion test](src/gameTest/java/art/arcane/witchery/chronicle/CompanionTests.java) checks every species through dismissal and recall. It explicitly clears the arrival block and waits until the summoner is tracked. Calling into an obstruction still fails.
2. **Specialization trees.** Each character can train all seven studies, one at a time. [Path tests](src/gameTest/java/art/arcane/witchery/chronicle/PathTests.java) cover the six ranks, the four choices in order, older profiles, the 28 techniques, retraining, stale requests and book recipes. [Chronicle tests](src/gameTest/java/art/arcane/witchery/chronicle/ChronicleTests.java) exercise the branch effects and cooldowns.
3. **World encounters.** Invite hostile patrols on Nights page 2, then summon on pages 3–5. The [encounter tests](src/gameTest/java/art/arcane/witchery/chronicle/EncounterTests.java) check consent, the spawn cost, shared nightly cap, dawn, expiration and profile identity.
4. **Craft to Exile 2 equipment.** [Relic tests](src/gameTest/java/art/arcane/witchery/chronicle/RelicTests.java) cover drops, all twelve recipes, equipped slots, base attacks and shared recovery. [Pack tests](tools/packtest/PackInteropTests.java) check live level thresholds and damage against hostile mobs. The full client playtest remains milestone 5.

## What is implemented

| Area | Code entry point | Behavior |
| --- | --- | --- |
| Progression | [ChronicleRules](src/main/java/art/arcane/witchery/chronicle/ChronicleRules.java) and [Chronicle](src/main/java/art/arcane/witchery/chronicle/Chronicle.java) | Seven studies with independent six-rank training. Changing paths preserves training and the shared path cooldown. Existing transformations and Dream travel gate supernatural abilities. |
| Event credit | [ChronicleEvents](src/main/java/art/arcane/witchery/chronicle/ChronicleEvents.java), WitchCropBlock, WitcheryEventHooks, RiteHeartBlockEntity, Vampirism, DreamTravel | Credit mature player harvests, eligible kills, completed rites, positive blood gain, Dream returns and End arrival. No client packet can post training counts. |
| Companions | [FamiliarBinding](src/main/java/art/arcane/witchery/familiar/FamiliarBinding.java) and [Gifts](src/main/java/art/arcane/witchery/chronicle/Gifts.java) | Charm companions extend WitchPet. The four new species append IDs 4–7 and preserve IDs 1–3. All seven can use their own gift immediately. The four cross-species aspects still unlock with trust. The 16-block check still requires a live summoned familiar. |
| Talents | [Specializations](src/main/java/art/arcane/witchery/chronicle/Specializations.java) | Rank 2 improves each gift. Choose a branch at rank 3, a vow at 4, a [technique](src/main/java/art/arcane/witchery/chronicle/PathArt.java) at 5 and a mastery at 6. [Talents](src/main/java/art/arcane/witchery/chronicle/TalentPages.java) compares each pair and spends one offhand amethyst shard to clear this path’s choices. Training and timers survive. |
| Patrols | [Encounters](src/main/java/art/arcane/witchery/chronicle/Encounters.java) and [NightAdversary](src/main/java/art/arcane/witchery/chronicle/NightAdversary.java) | One group on six of eight nights. One optional boss per night. Separate daily limits from the challenge. Attackers persist the player, slot, night, phase change and expiration. |
| Equipment | [Regalia](src/main/java/art/arcane/witchery/chronicle/Regalia.java) and [RelicFocus](src/main/java/art/arcane/witchery/chronicle/RelicFocus.java) | Twelve fixed recipes, pair effects, full sets, three boss drops and one shared focus cooldown. Server checks path access, stage, RPG level, visibility, hostility and target distance. |
| Night events | Chronicle, ChronicleEvents and Gifts | Eight phase-linked challenges with contextual effects. The Overworld supplies the clock in both supported dimensions. Player checks are staggered over 200 ticks. One victory per character per world day, recorded before awarding ordinary seeds. |
| Field Grimoire | [Item and messages](src/main/java/art/arcane/witchery/chronicle/FieldGrimoire.java) and [client screen](src/main/java/art/arcane/witchery/client/GrimoireScreen.java) | Six tabs with standard focusable buttons. Only initial item use opens a screen. Refreshes and actions require a held book and valid indices. The server rechecks the displayed profile, action, cooldown and eligibility. |
| RPG bridge | [ExileCharacter](src/main/java/art/arcane/witchery/integration/ExileCharacter.java) | A read-only lookup of `Load.Unit(Entity).getLevel()` and `Load.player(Player).characters.current`. RPG lookup errors pause the profile and log one warning. Without Mine and Slash, the standalone profile ignores level gates. [ExileCombat](src/main/java/art/arcane/witchery/integration/ExileCombat.java) adapts focus hits separately. |
| Guidebook | [PathGuide](src/main/java/art/arcane/witchery/chronicle/PathGuide.java) and [GuideBookPages](src/main/java/art/arcane/witchery/item/GuideBookPages.java) | The Seven Paths uses the same page, contents and bookmark system as the other Witchery books. Thresholds and techniques come from the gameplay definitions. The Field Grimoire recipe now takes wheat seeds so vanilla Book and Quill stays craftable. |
| Optional overlay | [Pack files](pack/cte2-2.1.4/config) | The Sleeping Bell tracks eight seals. The Seven Paths tracks 28 optional choices, one independent row per study. Both use Development (group `5F2CCE8075FCC994`). Open Loader supplies three Mine and Slash dimension records and a Better Combat dagger moveset for the Arthana. |

## Chronicle 5 mechanics

- [PathPerks](src/main/java/art/arcane/witchery/chronicle/PathPerks.java) reads only an existing active, eligible character. [PerkTests](src/gameTest/java/art/arcane/witchery/chronicle/PerkTests.java) exercises real callbacks with isolated server players. Branch and technique descriptions drive the reference book and the new Craft tab. The server validates choices in order as before. Training-only events call Chronicle.train so trades, contracts and minion kills cannot advance the campaign’s kill counts.
- [GraveHost](src/main/java/art/arcane/witchery/chronicle/GraveHost.java) uses the original enslaved effect plus InfernalInfusion ownership. The player tick checks an eligible host once per second, with a maximum of five minions considered for the shared hit. Explicit orders check immediately against the same timer. The Mine and Slash bridge never retries a failed RPG attack as vanilla damage. This is bonus damage credited to the owner. Ordinary minion AI and attacks remain intact.
- A Necromancer who drops the cauldron trigger is recorded as a UUID on the casting block entity. BrewRituals passes the online summoner only to raising. Terrain changes retain their original fake player. Rain droplets carry the UUID in Forge persistent data. Unattributed or transported brews never guess a nearby owner. Spectral Stone and direct raising already bind the player. Binding and XP costs are ordinary Witchery and Minecraft state shared outside the Chronicle slot.
- New per-slot state consists of wandQuarters and the rootsAfter, feedAfter, huntAfter, wandAfter and hostAfter game-time deadlines. Old slots start with zeroes. The existing imp LastGiftTime uses real elapsed time. Switching or retraining does not reset any timer. The client and server must both use protocol 107 because Talents now has eight pages.
- Use the optional overlay from this revision for current talent text. It keeps the two chapters, 36 tasks and advancement IDs stable. No external service, new dependency or extra quest currency is required.

## Save and balance boundaries

- Forge player persistent data under `PlayerPersisted.WitcheryChronicleV1` contains `local` or `slot_<number>`. Each has its own path, training, bond counts, watch, victories, recovery timers and seal count. Keys include `branch_<PATH>`, `vow_<PATH>`, `art_<PATH>`, `mastery_<PATH>`, `artAfter`, `sixRanks`, `patrols`, `patrolDay`, `bossDay` and `focusAfter`. Absent values leave choices open and patrols off. Keep names stable and leave the persistent root at V1. A fresh key or an ordinal-based migration would risk losing existing profiles. Do not rename the path or species enum constants or reorder the chapters without a migration. The game clock governs cooldowns. The Overworld daylight clock governs event windows.
- Each slot upgrades once on access. A valid Chronicle 3 branch at the old rank 2 receives at least the new rank 3 threshold. A valid vow with its branch at old rank 3 receives at least rank 4. The server awards the corresponding advancements and sets `sixRanks`. Higher training is preserved. Gift recovery ranges from 90 to 51 seconds before seal and familiar adjustments. Living Art checks only a matching deed on the active eligible study and shares one 600-tick timer across studies. It keeps working at the training cap.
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

## Original Witchery comparison for Chronicle 3

| Priority | Behavior and test coverage |
| --- | --- |
| 1. Vampire bosses | `LegacyBossTests` covers every original Witchery mob implementing `IBossDisplayData`. Gulg, Mog and Leonard join the same list used for lethal vampire damage and book pages. Both the existing `witchery:vampire_book_bosses` tag and Forge bosses count. |
| 2. Paralysis | The same nine mobs keep their movement speed and velocity under Howl. The control cow loses both. |
| 3. Equipped backpacks | `BackpackTests` exercises Curios, the pack’s Open Loader back-slot tag, six backpack tiers and the contents UUID. Backpacks stay in player-bound storage so nearby players cannot pick them up. |
| 4. Villager groups | `ResidentGuardianTests` and `ResidentAlarmTests` exercise named MCA residents across a saved group reload. Exact UUIDs stay available for targeted magic. |
| 5. Beds | `ForgeBedTests` supplies a test-only non-vanilla bed with no part or facing properties. The collector accepts a propertyless bed only at the exact respawn position. A two-block bed must have a verified partner before that partner can supply a sample. |
| 6. Settings | `ConfigDraftTests` covers staged saves, defaults, nested Chronicle keys, numbers and lists. The screen uses Forge’s own spec and sends no editing packets. Only client settings are editable in multiplayer. |
| 7. AI, rendering and multiplayer | `FlyingCompanionTests` includes the 2,400-tick limit across a reload. `ObserverTests` captures outgoing Forge payloads for two server players. The opt-in client checks the active renderer maps, terrain models, held items, armor poses and settings. |

The Spirit World session uses the existing physical and Spirit recovery lists for tagged Curios stacks. It records the slot group, index and cosmetic flag alongside the item NBT. Transfer only happens after travel succeeds. Restoration tries the same valid empty slot first, then the vanilla inventory, then leaves the record pending. Login retries only the player’s current side. A manifested player cannot withdraw from either list. The pack-specific item tag is `witchery:dream_backpacks`.

The 1.7.10 source and earlier replay evidence are indexed in the [renderer comparison](PORTING_MANIFEST.md#original-client-renderer-registrations) and [network inventory](PORTING_MANIFEST.md#network-packets-packetpipeline). For the remaining clothes, `ItemWitchesClothes` uses a 0.45 outer scale on the two hats and 0.61 on robes and shoes. `ItemDeathsClothes` hides the gear on invisible wearers. Both models now respect those rules and retain the armor stand display exception. The client check exercises standing, crouching, riding, bow, blocking and young poses, including reuse of the same baked model after invisibility.

## Build and verification

Use JDK 17 and the wrapper (Gradle 8.8). Use the repository’s local workstation workflow. The ordinary `build` task deploys to a machine-specific directory, so packaging uses the individual tasks below. Run data generation and packaging separately.

```sh
./gradlew --offline runData -x downloadAssets
./gradlew --offline jar reobfJar
python3 tools/pack_chronicle.py --jar build/libs/witchery-1.0.8-chronicle.6.jar --bundle
./gradlew --offline -PwitcheryGameTestGroup=actors -PwitcheryGameTestHeap=5g runGameTestServer -x downloadAssets
./gradlew --offline -PwitcheryGameTestGroup=world -PwitcheryGameTestHeap=5g runGameTestServer -x downloadAssets
./gradlew --offline -PwitcheryGameTestGroup=brews -PwitcheryGameTestHeap=5g runGameTestServer -x downloadAssets
```

The three runs use fresh worlds so each server saves fewer test arenas on shutdown. The source tree contains 773 annotated tests. The focused Chronicle suite overlaps the world group. Only the shared config helper is included in every group.

| Group | Scope | Tests |
| --- | --- | ---: |
| `actors` | Entities, items, transformations, networking, configuration and integration | 243 |
| `world` | Blocks, rites, dimensions, Chronicle and the remaining packages | 281 |
| `brews` | Brewing and legacy world migration | 249 |

Omit `-PwitcheryGameTestGroup` for the full suite in one world. New packages default to `world`. Omit `-PwitcheryGameTestHeap` to use the JVM default. The example allows up to 5 GiB per test server. Leave room for Gradle, native memory and the operating system. These options leave the client, normal server and shipped mod unchanged. HotSpot now exits the test process on heap exhaustion, even if a worker fails after the assertions finish. Check for both the test summary and a clean server exit.

With an empty Gradle cache, first allow dependency resolution and ensure the local Minecraft assets index exists. The headless checks here used the 1.20.1 index and skipped client asset downloads. The optional ZIP is written to `build/distributions/witchery-chronicle-cte2-2.1.4.zip`. It contains only the seven configuration files. The optional `--bundle` flag also writes a private test ZIP with that configuration, one locally built JAR under `mods/`, setup instructions and an offline player guide. It checks the version and verifies the embedded JAR’s SHA-256. No third-party dependencies or saves are bundled. Use `python3 tools/pack_chronicle.py --check` for a source-only check. Review any data generator diffs for unrelated ordering changes.

After changing study names, thresholds or branch choices, keep [path_quests.py](tools/path_quests.py) in sync. Run `python3 tools/path_quests.py --write` to regenerate the 28 advancement definitions and their FTB chapter. Preserve the numeric row keys, the four column positions and existing advancement IDs for saved teams. The pack check compares the generated text and IDs before packaging.

### Client checks

Run `./gradlew -PwitcheryClientChecks runClient` with a display and Minecraft assets. The optional source set uses a new directory under `build/client-checks`. It opens the title-screen settings, starts a temporary flat world, checks the renderer registry and worn models, filters the nested world settings, exercises Cancel and Save, turns a guide page and verifies its bookmark, then chooses all four Hedge Witch talents through the live grimoire and checks each lock. The client exits after logging `Chronicle client checks passed`. The ordinary client and packaged mod exclude this test code.

### Pack smoke test

With Python 3.11 or newer, pass the directory containing the pack’s `mods`, `config` and `defaultconfigs` folders.

```sh
python3 tools/cte_smoke.py "/path/to/Craft to Exile 2"
```

The runner builds in a disposable directory, selects 16 local mods by ID, reads the pack’s quest settings, chapter groups, Curios back slot rules and combat preset, then applies this fork’s configuration there. It does not modify the instance or copy any save. Use `--offline` once Forge 47.4.23 and its dependencies are cached. The optional `--gradle` argument accepts an absolute Gradle executable path. The scratch project supplies a default mixin reference map so ForgeGradle translates MCA’s production method names during development. The installed JARs stay intact. The pack tests and their direct references to third-party APIs stay outside the normal mod classpath.

The test uses Mine and Slash, its Compatibility add-on, Library of Exile, Dungeon Realm, The Harvest, Ancient Obelisks, Curios, Sophisticated Core, Sophisticated Backpacks, Player Animator, Architectury, MCA, FTB Library, FTB Teams, FTB Quests and Open Loader. It exercises both Witchery chapters in isolation with the pack’s chapter groups. The complete modpack, Better Combat animation and client GUI require separate testing.

### Results for Chronicle 6

Both private builds use Java 17 and the Forge 47.4.10 development baseline. The pack test uses Forge 47.4.23. For these runs, isolated scratch projects resolved ForgeGradle 6.0.54 and MixinGradle 0.7.38, skipped client asset downloads and used a local 1.20.1 asset index. Both JARs were reobfuscated. The ZIP checks compare JSON resources and verify JAR digests. The standalone ZIP omits the pack configuration and its JAR contains no Mine and Slash API references.

- Plain Forge 47.4.10 passed all 33 focused GameTests with the shared code and all 33 again with the isolated standalone adapters. The earlier 31/33 run exposed an unloaded mirror chunk and a finite seal checking placement before expiry. Trials now require entity tracking, and the server stores a deadline before removing a bound undead.
- Forge 47.4.23 with the 16 selected Craft to Exile 2 v2.1.4 mods passed 43/43. FTB Quests loaded 2 chapters and 36 quests. A rank-one Gravewatch at RPG level 60 spent 6 power and reduced the husk from 20.00 to 17.70 health. The integration check waits for stat initialization and spawn protection, then tests an unobstructed shot. A separate test checks targeting behind a wall. These checks establish the damage route. Balance still needs playtesting.
- The Forge 47.4.10 client check on a virtual display passed for the shared code. It checked 18 held models and their textures, 679 block states, renderers, settings, the 41-page book, bookmarks and the talent UI. After correcting the chart texture references, there were no missing Witchery model textures in the log. Offline authentication, absent optional mods and uninstalled vanilla menu and sound assets produced warnings. Data generation reproduced the tracked resources.

Full-pack client and dedicated multiplayer play, long-term altar economy, challenge tuning, and migration of real saves remain unverified. The complete historical regression suite was not rerun. The two editions share world IDs, so never install both together.

| Private test artifact | SHA-256 |
| --- | --- |
| `witchery-1.0.8-chronicle.6.jar` | `3ff9d53e3f95b1c75ac74ff6f5969d770b5f0f279b690413434a8e3115a60c01` |
| `witchery-1.0.8-standalone.6.jar` | `751ec4ceacead8bf98b3ed2ebb95208654bca227dcd0a62f9bebf879412b929c` |
| `witchery-1.0.8-chronicle.6-cte2-2.1.4-test.zip` | `3c3e3244ecf4a53cd6fc65fb78ba6a3e745e75e01831aa14d62e6b08caff3f67` |
| `witchery-1.0.8-standalone.6-test.zip` | `97cb8d91dfde640b11d13dafe9bf5a3706f3161638f58121782bc170c57c7b6b` |

### Results for Chronicle 5

The private test bundle targets Craft to Exile 2 v2.1.4. Java 17 and ForgeGradle compiled the main sources, normal GameTests and optional client checks. The reobfuscated JAR passed the bundle resource checks. The ZIP has one JAR, two FTB chapters, five Open Loader files, a setup note, the Markdown guide and the 13-page PDF. The PDF has 85 internal links. Its seven sets of deed thresholds, 14 branch names and 28 technique names were checked against the game data.

| Check | Outcome |
| --- | --- |
| Standalone Forge 47.4.10 | All 82 selected GameTests passed. This includes Chronicle, brew and ritual regression cases, imp contracts, bolt behavior, inventory, book navigation and observer checks. The six new tests use isolated server players. Imp and wolf owner checks register their player in the level during the test. |
| Craft to Exile 2 subset on Forge 47.4.23 | All 36 GameTests passed using 16 real pack dependencies. FTB Quests loaded 2 chapters and 36 tasks. The run includes live level gates, three dimensions, the three foci, the six action tests, backpack travel and resident compatibility. |
| Mine and Slash 6.4.13 | A rank 3 Wraith’s bound husk triggered a Shadow hit at RPG level 60. The target went from 20.0 to 16.79 health. The immediate follow-up was blocked on the same three-second timer. This sample verifies the damage route. Balance still needs playtesting. |
| Client on Forge 47.4.10 | The scripted check ran under Xvfb before the cauldron owner fix. It checked 61 entity renderers, 30 block entity renderers, 678 states, nine held items and 13 garments in six poses. It opened the reference book, synchronized a bookmark, selected talents and reached Craft. The final server changes compiled with the same client sources. |

Use the Gradle tasks above for a fresh run. The checks here used warmed, isolated ForgeGradle projects and the generated userdev server launch classpaths. The pack run overlaid freshly compiled changed classes on the prepared fixture. Terrain from disposable test worlds was reused, with fresh player and entity data. Offline client authentication, icon and optional pack asset warnings occurred. An earlier fixture logged a Sophisticated Core configuration watcher warning during startup. The overlay does not distribute that config. A full modpack client, long combat sessions, two-player live play, physical item-drop ownership through a cauldron restart, and a real save upgrade remain unverified. The raising test exercises the ritual pulse and rally with a supplied summoner.

| File | SHA-256 |
| --- | --- |
| `witchery-1.0.8-chronicle.5.jar` | `f9cce44a3eaa08e2d66350f828373039edbcf15db6a2728556ee1b621db5cf42` |
| `witchery-1.0.8-chronicle.5-cte2-2.1.4-test.zip` | `e2fd19f6639058d816c6f4c47278e504b8d087ce91ce78728ca4c851262ea59d` |
| `Witchery-Seven-Paths-Guide.pdf` | `3d0a796cd8b7e120b3d8c6ffeb491db7bef6874b73cc08ef4c705021ad8fd304` |

### Results for Chronicle 4

The [tested code](https://github.com/Russianranger/witchery/commit/af12b1cf085654dac0b7b4401821505c91e8e884) for the private `1.0.8-chronicle.4` build uses Forge protocol 106. Main, all normal GameTest sources and the optional client checks compiled on Java 17. The reobfuscated JAR passed resource checks. The test ZIP contains the same JAR, both quest chapters, five Open Loader files, setup notes and the player guide.

| File | SHA-256 |
| --- | --- |
| `witchery-1.0.8-chronicle.4.jar` | `bdfa1f5ba33367bf7f8ba3911fa57f6d8e7ed6e3a0b8dc3fe1a86b5d169cd3d3` |
| `witchery-1.0.8-chronicle.4-cte2-2.1.4-test.zip` | `05e7a68d9c58476d077a4f7c0be66b117cf0d77bf407ee66b87f40cc3f5057c2` |

- The 2.1.4 client export sets `key.ftbquests.quests` to U in `config/defaultoptions/keybindings.txt`. Its English FTB localization names group `5F2CCE8075FCC994` Development. Checking the original export’s 72 quest SNBT files found no collision between the 74 Witchery IDs and 2,695 pack IDs.
- On Forge 47.4.10 the opt-in client finished successfully with software OpenGL. It exercised the original settings, 61 entity renderers, 30 block entity renderers, nine held items, 678 states and 13 garments across six poses. The client opened The Seven Paths, turned the first page and checked the synchronized bookmark. It used the live grimoire with 75 simulated harvest credits, choosing Herbalist, Solitary Flame, Gatherer’s Step and Living Art. Both buttons locked after each choice. The saved test player contained all four selections. The advancement file recorded the four corresponding Hedge Witch criteria.
- A Forge 47.4.10 server passed all **33 focused checks**. This used the Forge development launch classpath with the game test server target and only Chronicle, BookNavigationTests, WitcheryCreativeInventoryTests, ObserverTests and the shared config helper. The new tests exercise all seven rank ladders, the 28 techniques, both masteries, matching deeds, recovery, paid reset, stale selections, migration, guide structure and the three distinct 2×2 recipes. The server saved its world and exited with status 0.
- Forge 47.4.23 passed **30 of 30** required tests with 16 selected mods from the Craft to Exile 2 export. FTB Quests loaded five groups, two Witchery chapters and 36 quests. Tests checked both quest chains against their advancement IDs, including four linked decisions per study and no dependencies between studies. Open Loader injected both data packs. The live Mine and Slash level change, focus damage, dimension settings, backpack round trip and MCA checks passed. This run overlaps the standalone Chronicle tests.
- The first pack Gradle daemon exited during startup. The successful run launched the same compiled Forge game test target directly in a fresh copy of the fixture, with a 2,450 MiB heap and five visible processors. The server saved all dimensions and exited with status 0. The client checks used the Minecraft asset index without the optional resource packs. Network service and optional resource warnings did not prevent the local test.

The new tests simulate an old character from persisted tags. A real upgraded world, controller input, a full 407-entry modpack client and live team quest sharing remain to be checked. The full grouped suite below last ran on Chronicle 3.

### Results for Chronicle 3

The [tested code](https://github.com/Russianranger/witchery/commit/8a82b4d5b584bc93b3bcb95e4637f7ea6816a73b) corresponds to the private test build. The JAR SHA-256 is `917e004a7b558c4b666c2bc4729e9dea33b160a93dff486c0f970a35890bd2da`. The optional Craft to Exile test ZIP SHA-256 is `ab05360777d9ffce7143f028f1bac7e1509d73b2df63b5d727e33ab3232e161a`.

- Java 17 compilation, data generation, reobfuscation, pack checks and ZIP validation passed. The data generator reordered two Critter Snare loot properties. The tracked order is unchanged. The runtime JAR has 4,872 entries, including the optional backpack tag, the updated boss list and the Forge config screen. No QA classes ship.
- Forge 47.4.23 passed all **22** selected GameTests with 16 dependencies from Craft to Exile 2 version 2.1.4. Open Loader injected both data packs. The inventory run equipped a diamond-tier backpack holding seven diamonds, traveled to Dream, manifested, returned and woke. It checked the original contents UUID and item count, then freed one slot with a ghost pickup pending. Repeating recovery yielded exactly one bag. The other new cases covered both MCA resident types in alarms and Treefyd groups.
- Two single-world runs passed all **754 required tests** across 378 batches on Forge 47.4.10. Neither finished shutdown cleanly. With a 3,580 MiB heap, a Minecraft lighting worker hit a Java heap error during the final save. I stopped that run. With a 7 GiB heap, the process was killed during the same save (exit 137). The logs showed slow ticks. This stress test provides no gameplay performance figures.
- The grouped rerun passed **243/243** actor tests, **262/262** world tests and **249/249** brewing and migration tests. Each server saved its own disposable world and exited with status 0 using a 5 GiB heap limit. The isolated launcher used the same compiled gameplay code and loaded only the test classes for each group. Gradle selected the same sources. All three groups also compiled independently. Keep packaging in a separate directory during long runs, since Gradle may replace files.
- The first isolated world run caught a timing assumption in `VolcanoTests`. It pulsed a rite immediately after spawning three pigs. The fixture now waits until the level tracks all three before setting their precise positions and triggering one pulse. The expected locations and production rite are unchanged.
- A focused Forge 47.4.10 server passed all **20** required tests for boss pages and mortality, paralysis, modded beds, config drafts, flying companions and observer packets. The focused checks are part of the baseline suite.
- A Forge 47.4.10 client with software OpenGL opened a temporary world. The client found 61 entity renderers, 30 block-entity renderers, seven held models and 678 block states. It generated vertices for 13 garments across six poses and checked invisibility and model reuse. The first search test caught a recursive cursor callback. With the guard in place, world access, nested search, Cancel, Save and restoring the initial option passed.
- Two Forge 47.4.10 survival clients joined the same temporary flat world over IPv4 loopback. The joining client observed the other player’s disguise (form 4 and matching alias) and scale 0.4, attached to and released the scrying camera, regained normal gravity, received an upward push, died, respawned, entered the Nether and returned to the Overworld with the other player visible. This run used an isolated test harness outside the mod. `ObserverTests` keeps separate regression coverage for the outgoing sound, particle, camera, scale, motion and player-data packets.
- The pack tests use the exported dependency versions in a Forge development environment. The smaller client test uses baseline Forge. These runs leave a full 407-entry pack launch, controller feel, Better Combat animation and existing-world migration for separate playtesting.

### Results for Chronicle 2

- Java 17 compilation, data generation, reobfuscation, pack validation and test ZIP creation succeeded. The only unrelated data output was a property ordering change to Critter Snare, which was left out. All 39 changed JSON resources matched the packaged JAR. The item model parent and texture references resolved against Minecraft 1.20.1. Rendering still needs a client.
- **19 of 19 tests passed on Forge 47.4.23** with the earlier 14-mod set. A development run and a fresh temporary world both passed. Mine and Slash unlocked Hunter on a level change from 9 to 10 without resetting the character. MCA supplied both living resident types. FTB Quests loaded all eight linked tasks. Open Loader and Mine and Slash resolved the three dimension ranges.
- At first, firing immediately after creating an untracked caster and a fresh mob produced computed damage but no health loss. Clearing only the mob’s immunity also failed. Keep the player in the test level and wait for both sides to finish spawn protection and the mob to finish stat setup. The clean test uses the normal production damage path. No immunity override is shipped.
- On that clean run, the Blood Scepter reduced the target’s displayed health from 20 to 15.49, Ash Brand to 16.32 and Hollow Bough to 17.58. The caster was at level 30, 40 or 50 respectively and used a separate husk for each attack. Target rolls and defenses vary, so use these measurements only to confirm that the attacks landed.
- The pack log reported an unavailable client animation layer in Mine and Slash’s PlayerAnimMixin and an unavailable Mojang public key service in the offline environment. Both were nonfatal. Authenticated multiplayer joins, controller navigation and production-client performance remain open.
- The complete Forge 47.4.10 run passed all **746** required tests in 11 minutes 2 seconds, including startup and world saves. The test server uses an in-memory copy of loaded Witchery settings. For the full run, use the following command with about 10 GiB available. A small default game heap previously led to severe slowdown after 650 cases. Run one game server at a time on memory-constrained hosts.

```sh
JAVA_TOOL_OPTIONS="-XX:ActiveProcessorCount=8 -Xmx5300m" ./gradlew --offline --max-workers 3 -Dorg.gradle.jvmargs=-Xmx2g runGameTestServer -x downloadAssets --info
```

## Chronicle 5 survival checks

1. Test a 180s speed bottle before and after Herbalist, Sun Dew and Twin Art. Check 180, 225, 240 and 270 seconds. Confirm ordinary potions and ritual gas keep their original duration. Fire two base Stupefy projectiles as a Second Sight Oracle with 20 charges. Check 17, then 15. Relog between casts to verify the half charge.
2. Have two players drop separate Tongue of Dog triggers into their own cauldrons. Watch each player rally only their own timed undead. Repeat with a dispenser, an interrupted rite, a Spectral Stone and a Brew of Raising. Check targets behind walls, a player ally, bosses, and repeated Necromantic Stone commands. Compare host damage at RPG levels 30, 60 and 90 with and without three extra minions. The owner and target still pass through RPG mitigation.
3. Confirm the second customer sees full demon prices, including after the first disconnects. Check an unsigned contract, a different signatory, low XP, power, affection, the shared imp wait and Cinder Pact spells targeting another player. The charm companion must never offer these contracts.
4. Check the Craft tab with every branch and both masteries, reset at rank 6, swap character and return. Confirm no free second cooldown, no free cast on a menu click and no grimoire progress lost. Compare any older hand-edited quest files before merging the overlay.

## Wider pack playtest

1. Duplicate a real Craft to Exile 2 v2.1.4 instance and test with a fresh world. Compare normal boot and dedicated join with the same Chronicle JAR. Check the six tabs at small GUI scale, gamepad navigation, long labels, cooldown refresh, closing on lag and shift-use. Read the 35-page guide, compare the two choice cards on each rank and inspect both FTB chapters alongside the original pack content. Grimoire content is currently English.
2. Earn the garden seal, die, reconnect and switch slots twice. Confirm the correct active study and cooldown. Compare individual seals against a two-player FTB team. Upgrade a copy of a real Chronicle 3 save with active and inactive branches. Check the R3 and R4 training credit once per slot. Test deletion and re-creation of a slot separately.
3. Compare a mature crop block break with the pack’s right-click harvest shortcut. Verify no credit on immature crops, canceled rites, passive machines, a dismissed pet or a second player’s familiar. Test positive blood gain and wolf-form kills on real characters.
4. Watch all eight phases, skip one night, relog mid-challenge, move between the Nether and Overworld and repeat with night events disabled. Compare combat pacing and actual mob levels in Dream, Mirror and Torment against adjacent pack content. Test Arthana attacks, brews and curses against scaled enemies.
5. Summon each charm animal, sit and dye it, bind it and recall it. Check the Raven and Imp in flight, the Snake’s coil and the Wolf’s stride. Compare both rank-4 vows with and without the owner’s pet in range. Check both cooldowns after paid retraining.
6. Invite a patrol in a field. Try all three boss fights from Nights pages 3–5. Check the boss bar, the half-health transition, attribution on a pet kill, and distance, dawn, logout and slot-change cleanup. Compare full sets against two mixed pairs. Try a focus beside a wall and against a passive mob. Measure time to kill at levels 30, 50 and 80 before tuning.
7. Profile the Dream and long owl flights on the intended hardware. Keep independent rights and distribution review separate from repository access.
