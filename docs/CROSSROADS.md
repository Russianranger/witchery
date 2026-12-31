# Witchery Chronicle 10 • At the Crossroads

This guide covers the two complete Forge 1.20.1 source editions. The Java 21 branch has a separate playable subset and separate saves. See the README on that branch before playing.

## Rescue a villager before sunrise

Open your Field Grimoire in survival. In a Witches’ Cauldron use nether wart, packed ice and 400 altar power for Rimeglass. Do not invert the ingredient. Prepare splash delivery for a rescue. Aim directly at a vanilla zombie villager or an MCA zombie villager with mod integration enabled. A direct hit grants twelve seconds of protection from fire and orders your own bound troops and Gravewatch to hold fire. Lead the patient into shade, apply Weakness and use a golden apple. The cure still takes time. Allies of other players and ordinary monsters remain dangerous.

After Baba Yaga teaches Frost, prepare Still Hour at the crystal ball with one packed ice and 500 altar power. Within ten minutes, crouch as the splash lands to protect the patient for 45 seconds. It shares the preparation slot with Leonard’s tithe vision. A second keeper cannot take over an active rescue. During a village assignment, a successful nearby conversion of the marked patient earns all three points.

* Directly splash a skeleton drawing a bow. An early splash marks the draw for five seconds. Follow with Stupefy, Confundus, Impedimenta or a commanded host attack while the bow is drawn. The archer can redraw. Another interrupt has a twenty-second recovery.
* Crouch and use a drinkable dose on a full boiling Witches’ Cauldron before adding ingredients. Use a reagent once to inspect the result, again within five seconds to feed one unit. This applies for one batch. Tossing a whole stack still risks wasting the stack.
* Splash the active cache ring in a pressured Frozen Reliquary after breaking the sigil. The first qualifying splash adds three seconds.

## Earn a commission

Choose **Ledger → Local affairs** in the Overworld. Stand close to a hobgoblin, a bell or road post, a planted field or an inhabited settlement. A rainy clearing can offer storm work. A portable wilderness patrol is available without generated structures. Return to the displayed location with three assistance before dawn. The job is per character and checks loaded terrain.

* A nearby listed quarry earns one. Field work accepts mature witch herbs. A successful local rite earns two, with one extra for a consumed visible sky seal. A supply donation earns two. After rank three, each of the fourteen branches has a different paid or conditional action.
* Send a trusted familiar for one point. A native species task requires four trust and a nearby companion. It shares the gift cooldown. A cat reveals threats, a toad gathers a sample, an owl slows falling, a raven tracks nearby troops, a wolf shields residents, a snake clears poison and an imp can repay debt.
* Harvest a sample, run Herbalist then Alchemist at the Greenhouse, and dispatch Forestry or Masonry through a Witching Post. Return with one Whiff of Magic and one string for a complete delivery. A spirit offering by a brazier or fetish can instead reveal threats.
* Travel 64 blocks from the site. Seal a food parcel in the ledger, then return for two points. Carry additional provisions in a piloted broom with an Otter Brush, Summit Shaft or Swallow Shaft to earn three. The parcel is spent at pickup. Your pannier stays intact.
* Settle on site to receive two trade goods and five standing. At 50 standing choose a sponsor before earning assistance. At 75 earn a Lucid Thread. At 100 claim that court’s named banner once. Check Patrons for a service that clears one debt. The Crown can complete an emergency assignment on its shared cooldown.

The previous site stays in the ledger. Return within sixteen blocks on the next day and spend a dream memory there to learn a route.

## Prepare a second expedition

A whispered dream on a safe return, an endured Torment trial, a rank-three Oracle commission, and returning to yesterday’s site each offer routes. Only one clue can be held. A clue reveals a third option at a cleared Mirror room. Only a successful third-door deployment uses the clue. The first completed room removes its matching secondary hazard from the finale. The final room keeps its own hazard.

In standalone, completing a circuit also restores the clue. In Craft to Exile 2, participating survival characters with an open profile earn the clue on a verified Dungeon Realm full clear. Each character remembers its last 64 map instance IDs. A shared team quest is insufficient. Map clear rewards, items, XP, loot and dimension tuning remain under pack control. Circuits require level 80 in the pack.

Torment tracks local kills even after 10,000 lifetime hunts. A pledged patron can reduce the three-kill requirement by one in exchange for one debt. The debt remains after failure. Survive at least two minutes and finish within five.

## Tend the estate

The Hearth can deliver to inventory or store up to 64 goods per duty. A shift waits when fewer than eight spaces remain. Defence reserves 500 power against both labour and Gravewatch construction. Shots and wards can spend the reserve. Redstone pauses the station. Forestry uses four saplings or propagules for six matching logs. Inventory must contain the alternative species to show its option.

Pin one promoted troop for command priority. The Glass Heart prioritizes burning or hurt troops. Check Living armour for separate belt and chest status. At growth five a Soul Forge can switch Living Bark between double recovery while rooted on dirt and half recovery while walking. Combat pauses that recovery for five seconds.

## Compatibility and maintenance

Pack installations use Forge 47.4.23 and protocol 112. Standalone uses Forge 47.4.10 and 112S. Replace both client and server together. The optional FTB overlay contains 17 chapters, eight seals, 28 talent decisions and 238 field notes. Existing IDs are preserved. Older missed action-only notes may require repeating the action. Search for At the Crossroads under Development. JEI adds help for the three paired brew ingredients. Jade supplies station hints. Extend the field_beds, road_posts, quarry and provisions tags with a data pack.

Apply common changes to both 1.20.1 trees, then merge standalone into the 1.21.1 port. Keep the latter’s build, native sources and resources. Keep ExileAtlas and its compile-only dependencies on the pack branch. From a checkout run the following, replacing directory names with the three sibling worktrees.

```sh
python3 tools/verify_editions.py ../pack ../standalone ../port
python3 tools/pack_chronicle.py --check
./gradlew -PwitcheryGameTestGroup=chronicle runGameTestServer
```

On the pack branch use tools/cte_smoke.py with a copy of the 2.1.4 instance for the additional pack tests. On the port branch use the native Gradle tasks described in its README. On 1.21.1 also run python3 tools/port_talents.py --check. Matching reference sources alone does not certify port coverage.
