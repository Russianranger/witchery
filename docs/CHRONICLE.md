# The Field Grimoire

*Witchery Chronicle · Forge 1.20.1 · 1.0.8-chronicle.3 · Craft to Exile 2 v2.1.4*

A witch can spend the day gathering mandrake with a toad, follow the dead after sunset, then prepare a protective circle before dawn. The Field Grimoire records that work. The campaign can be finished as a mortal. Vampire and werewolf studies use Witchery’s existing transformations.

## Your first evening

1. Combine **one book, one ink sac and one feather** anywhere in the crafting grid. Each player should open a Field Grimoire once. In Craft to Exile 2, first select the character you want to play.
2. Start with **Paths → Hedge Witch**. Break three fully grown witch crops by hand. Garlic and belladonna are good starting choices. Planting, immature crops and automated harvesting earn no credit. A pack’s right-click harvest shortcut may skip the block break.
3. Open **Journey** and select **Seal chapter** on the first page. The progress bar counts your actions. Sealing is a separate step.
4. In **Nights**, choose **Watch each night**. The book shows tonight’s task, its special effect and the count. Leave the book closed while adventuring. You can opt out at any time.
5. Use **Paths** to change studies. **Sneak and use** the book to cast the current gift directly. Use **Bonds** to ask a nearby companion for help. The book does not pause the world.

The grimoire is replaceable. Its owner’s progress lives in the save. Making another copy never grants another reward. In standalone Witchery there are no RPG level checks.

## Seven paths

Choose one active study at a time. You retain ranks in other studies, even after changing paths or losing a transformation. Only the selected, currently available path earns training. Rank 1 grants the gift immediately. Rank 2 and 3 extend its duration, search range or number of targets where relevant.

| Study | RPG level | Training | Rank 2 / 3, cumulative | Gift |
| --- | ---: | --- | ---: | --- |
| Hedge Witch | 1 | Break ripe witch crops | 5 / 15 | Purge poison and follow a trail to a ripe plant. |
| Witch Hunter | 10 | Defeat hostiles | 5 / 15 | Clear blindness and reveal nearby enemies. |
| Vampire | 20 | Gain blood while a vampire | 3 / 9 | Turn invisible and highlight nearby living prey. Feeding at full capacity earns nothing. |
| Werewolf | 20 | Kill hostiles while shifted | 3 / 9 | Sprint with your nearby tamed wolves. Requires lycanthropy. |
| Necromancer | 30 | Defeat hostile undead | 3 / 9 | Slow nearby undead. |
| Demonologist | 40 | Kill Nether hostiles or demons | 3 / 9 | Extinguish yourself and resist fire. |
| Dream Walker | 50 | Wake from the Dream | 1 / 3 | Slow your fall, see in the dark and expose invisible mobs. Wake once to unlock the study, then train it on later visits. |

All path gifts share one recovery timer. All familiar talents share a second timer. Changing studies or recalling a pet cannot reset them. Base recovery is 90, 75 or 60 seconds at ranks 1, 2 and 3. Sealing 2, 4, 6 or 8 chapters reduces both timers by 2, 4, 6 or 10 seconds respectively on the next use. A fully trained elder recovers in 50 seconds.

## Talents

Open **Talents** while studying a path. At rank 2, choose **one** of its first two pages. Each path cast adds a benefit for 12 seconds and a drawback for 6 seconds. Both apply when you cast, even if the original gift finds no targets. The choices belong to that study and RPG character.

| Study | First branch | Second branch |
| --- | --- | --- |
| Hedge Witch | **Herbalist** regenerates health but increases hunger. | **Briar Ward** resists damage but slows you. |
| Witch Hunter | **Tracker** grants speed but makes you glow. | **Sentinel** grants absorption hearts but slows mining. |
| Vampire | **Bat Veil** increases jump height but weakens attacks. | **Red Feast** regenerates health but slows you. |
| Werewolf | **Pack Leader** grants absorption hearts but makes you glow. | **Lone Stalker** grants night vision but increases hunger. |
| Necromancer | **Marrow Guard** resists damage but weakens attacks. | **Wraith** grants invisibility but slows mining. |
| Demonologist | **Hellsmith** grants haste but makes you glow. | **Cinder Pact** grants speed but increases hunger. |
| Dream Walker | **Mist Walker** grants water breathing but weakens attacks. | **Oracle** regenerates health but makes you glow. |

At rank 3, take one vow on page 3 or 4. **Solitary Flame** lengthens the branch benefit to 20 seconds and the drawback to 10. **Keeper’s Pact** shortens the path cooldown by 15 seconds when your bound familiar is within 16 blocks and adds 10 seconds when it is absent. These choices are optional.

To retrain, hold an amethyst shard in your off hand and choose **Spend shard to reset** on page 5. You lose that study’s branch and vow and keep its rank. Current effects and recovery timers continue.

## Familiars

For a new companion, craft a charm with one **Whiff of Magic**, one **gold ingot** and the three ingredients below. Use the charm on clear, solid ground. The animal arrives tamed and sitting. Naming the charm at an anvil gives the pet that name. Empty-hand use toggles sitting. Feed an injured pet to heal it and use dye to change its collar.

| Charm | Additional ingredients, one of each | Food | Movement |
| --- | --- | --- | --- |
| Raven | Feather, belladonna seeds, ink sac | Sweet berries | Flies |
| Snake | Rabbit hide, mandrake seeds, scute | Raw rabbit | Ground |
| Wolf | Bone, wolfsbane seeds, leather | Raw beef | Ground |
| Imp | Blaze powder, Infernal Blood, magma cream | Blaze powder | Flies |

Bind the new pet or a tamed cat, owl or toad using a medium ritual circle and 8,000 altar power. The [binding rite](../src/main/resources/data/witchery/recipes/rite_of_binding_a_familiar.json) takes a Tear of the Goddess, Odour of Purity, Whiff of Magic, a diamond and Infernal Blood. The [calling rite](../src/main/resources/data/witchery/recipes/rite_of_calling_a_familiar.json) uses a medium circle, 1,000 power, Breath of the Goddess, Hint of Rebirth and Whiff of Magic. Keep the bound animal alive. The base mod’s damage sharing and consequences of familiar death still apply.

Bring your summoned familiar within **16 blocks**. Defeat hostiles, break mature witch crops or complete circle rites to earn a bond point, at most once every ten seconds. The grimoire checks the living animal, owner, species and binding. Bond history follows the character and species across dismissals. A new animal of that same species inherits the history. Bond ranks rise at 4 and 16 points.

| Companion or aspect | Bond for other species | What it does |
| --- | ---: | --- |
| Cat | Native only | Clears bad luck and marks hostiles. |
| Toad | Native only | Purges hunger and poison and traces a mature crop. |
| Owl | Native only | Grants slow falling and traces the nearest dropped item. |
| Raven | 4 | Reveals undead and traces a dropped item. |
| Snake | 8 | Purges poison and slows arthropods. |
| Wolf | 12 | Speeds you and the familiar, then reveals enemies. |
| Imp | 16 | Grants haste and fire resistance. |

Each bound species has its own talent immediately. Any bound animal can also learn Raven, Snake, Wolf and Imp aspects at the thresholds above. Existing aspect unlocks carry over. Only the Wolf Charm summons the bindable Coven Wolf. Ordinary tamed wolves can still join the Werewolf sprint.

A single player can have one active binding. To dismiss a seated familiar, sneak and interact. Use the calling rite to restore it. A charm summons a new pet and does not replace that rite.

## The night watch

Night challenges follow the Overworld’s eight moon phases. They run from tick 13,000 up to 23,000 in the Overworld and Nether. Players opt in individually. A pulse occurs about every ten seconds while the challenge remains open. Its effect depends on what the watcher is doing. Watching on its own never spawns attackers. Page 2 controls combat encounters separately.

| Night, starting at full moon | Finish before dawn | Effect while unresolved | Reward ×2 |
| --- | --- | --- | --- |
| Blood moon | Defeat 3 undead | Follow a trail to nearby undead. | Garlic |
| The wild hunt | Defeat 5 hostiles | Sprint after your first kill for bursts of speed. | Wolfsbane seeds |
| Blighted fields | Harvest 4 witch crops | After your first harvest, pulses purge poison. | Mandrake seeds |
| Witch trial | Finish a rite | Crouch at a pulse to find a nearby circle heart. | Belladonna seeds |
| Infernal breach | Defeat 3 Nether hostiles or demons | After one qualifying kill, pulses douse you in the Nether. | Garlic |
| Haunted roads | Defeat 4 undead | Nearby undead grant night vision. | Snowbell seeds |
| The rival coven | Finish 2 rites | Pulses shield your nearby familiar. | Artichoke seeds |
| Silver harvest | Harvest 6 witch crops | Crouch to find ripe plants at each pulse. | Belladonna seeds |

A victory closes the event for that character. Sleeping through the night forfeits unfinished progress without a penalty. A server clock rollback cannot award a completed night twice. A server with a frozen daylight cycle will need to advance time or disable night events to allow campaign progress.

## Hostile patrols and boss summons

Seal the first two chapters, reach RPG level 10 and turn on **Watch each night**. On **Nights → page 2** choose **Invite patrols**. This is a separate choice for each character. Stopping either patrols or the watch dismisses attackers, and restarting the watch leaves patrols off.

Fight outdoors in the Overworld, on a non-Peaceful difficulty with mob spawning enabled. Patrols look for open ground 10–18 blocks away from tick 13,000 until 22,000. A group can be smaller on uneven ground. A cleared patrol stays cleared that night, even when you restart the watch. A completed seed challenge leaves the patrol and boss opportunities intact.

| Nights | Patrol | On a successful strike | Trophy |
| --- | --- | --- | --- |
| Blood moon and Haunted roads | Up to 3 Vampire Thralls | Regains health | Blood Sigil |
| The wild hunt and Witch trial | Up to 2 Roaming Witch Hunters | Slows you | Ash Sigil |
| Blighted fields and The rival coven | Up to 3 Hollow Sisters | Weakens attacks | Veil Sigil |
| Infernal breach and Silver harvest | No patrol | — | — |

Defeat your own challengers for trophies. Kills by your tamed animal count. Hold **two identical sigils** in your off hand, keep the book in your main hand and choose **Spend two sigils** on Nights page 3, 4 or 5. You may challenge any unlocked boss on any night, including a quiet one. Each character gets **one successful summons per night** across all three bosses. If no suitable ground is found, keep your sigils and try elsewhere.

Patrols last up to two minutes and bosses up to four. At half health the boss speeds up and its special attack gets stronger. Finish before dawn, stay within 48 blocks and keep the same character in the Overworld. Leaving, dying or ending the watch can end the fight without a drop. There are no refunds after a successful summon. Normal mob loot must be enabled to earn trophies.

## Relics and armor

| Nights page | Boss | Seals | RPG level | Unique drop | Effect on hit |
| --- | --- | ---: | ---: | --- | --- |
| 3 | The Red Countess | 3 | 30 | Blood Scepter | Shadow damage and up to one heart of healing |
| 4 | Warden of Ash | 4 | 40 | Ash Brand | Fire damage and weakness for 5 seconds |
| 5 | Hollow Matron | 5 | 50 | Hollow Bough | Cold damage and slowness for 4 seconds |

Use a focus while aiming at a visible hostile mob within 16 blocks. It checks the same seal and level requirements even after trading. All three share an **8-second cooldown**. Missing a valid combat roll spends the cooldown. A blocked line of sight or invalid target costs nothing.

Combine one ordinary leather armor piece with a gold ingot and a matching sigil to craft its faction equivalent. Collect a cowl, mantle, leggings and treads for each faction. **Relics** shows the number equipped. Starting at two seals and RPG level 10, each matching pair adds a 20-second benefit on a path cast. Blood grants night vision, Ash grants fire resistance and Veil grants slow falling. Two different pairs can be combined. Wearing four matching pieces also adds **25%** to that faction’s focus damage and cuts its recovery to **5 seconds**.

Study ranks 1, 2 and 3 give a focus 8, 10 and 12 base damage. Craft to Exile 2 applies Mine and Slash’s normal level curve up to level 100, then resolves a staff hit with the matching element. Actual damage depends on the target and character. Standalone uses a normal player hit with the same base values and secondary effects. These items have fixed set bonuses and no custom random affix pool.

## The Sleeping Bell campaign

Actions count after the character’s first grimoire use, including deeds performed before reaching their chapter. Seal pages in order. Counts are cumulative, so the first victory contributes to the sixth. The level thresholds use the current **Mine and Slash** level, independent of vanilla enchanting XP.

| Seal | RPG level | Requirement |
| --- | ---: | --- |
| The witch’s garden | 1 | Break 3 mature witch crops. |
| Chalk and flame | 10 | Complete 1 circle rite as caster. The [Rite of Protection](../src/main/resources/data/witchery/recipes/rite_of_protection.json) uses a small ritual circle, a feather, redstone and 500 power. |
| Moonlit trials | 20 | Win 1 night event. |
| A trusted companion | 30 | Open the grimoire near your bound familiar. |
| Through fire | 40 | Defeat 5 hostiles in the Nether or demons anywhere. |
| The sleeping bell | 50 | Return from the Dream. Prepare an Icy Needle before using a Brew of Sleeping. |
| Beyond the veil | 65 | Enter the End, or open the book there. |
| Elder of the coven | 80 | Win 6 night events in total. |

If the server disables night events, the third and eighth seals instead require a total of 3 and 12 successful rites. If character information is unavailable, the book pauses. Check that your class and character selection have finished loading.

## Craft to Exile 2 installation

Use a **copy** of a 2.1.4 instance and back up the world first. Install the same Chronicle mod build on both sides. Keep only one mod with the Witchery mod ID. There is no need to modify the pack’s combat configuration.

1. For a local build, follow the [handoff](../HANDOFF.md). The optional pack files are under [pack/cte2-2.1.4/config](../pack/cte2-2.1.4/config).
2. With the game and server stopped, merge that folder into the instance’s existing `config` directory. Alternatively, extract the configuration ZIP at the instance root. Apply to the server and clients. Preserve existing files. Check any prior files with the same names before replacing them.
3. Start a disposable world. Look for **Witchery • The Sleeping Bell** among side quests. Open the grimoire and confirm the RPG slot and level. If the screen shows Standalone, check the server settings and the installed mods before starting a campaign.
4. For a basic test, finish the garden chapter. Confirm the quest reflects the seal. Change RPG slots and open the book again. Its counters and active path should be independent. Return to the first slot and confirm the seal is intact.

The overlay adds a side chapter, gives the Arthana Better Combat’s dagger moveset, and supplies the following Mine and Slash scaling suggestions. These are tuning values for testing. They do not gate entry to any dimension or guarantee an item’s RPG damage classification.

| Witchery dimension | Primary levels | Secondary range | Mob tier | Strength multiplier |
| --- | ---: | ---: | ---: | ---: |
| Dream | 50–65 | 70–90 | 2 | 1.2 |
| Mirror | 65–80 | 80–100 | 2 | 1.3 |
| Torment | 80–100 | 90–100 | 3 | 1.4 |

XP and drop multipliers remain at 1.0. Quest tasks read player advancements. An FTB team may share completion, and vanilla advancement completion can survive an RPG character switch. **Journey is the authority for each character.** The optional quests have no extra XP, currency or item payouts. Existing Witchery transformation ranks and bindings still belong to the Minecraft player. Deleting and reusing a Mine and Slash slot can inherit that slot’s Chronicle.

## Spirit World backpacks

With mod integrations enabled, equipped Sophisticated Backpacks stay with the inventory where you found them. All six tiers from the pack are covered. Sleep with a diamond backpack and it stays in the waking world. Equip an iron backpack in Dream and it waits there during manifestation. When you wake, the diamond backpack returns with its contents. The next time you enter Dream, you get the iron one back.

If the original Curios slot cannot accept the bag, look in your regular inventory. If that is full too, make room and reconnect in the matching world. The bag remains saved until it can be returned. This also applies to bags collected as a ghost, which return on the waking side. Other accessories stay equipped.

## Bosses, wards and taglocks

Baba Yaga, Death, Gulg, the Horned Huntsman, Leonard, Lilith, the Lord of Torment, Mog and the Reflection can kill a vampire and supply a torn page for an incomplete vampire journal. Howl paralysis leaves these bosses mobile.

A Treefyd or alarm taught the living villager group recognizes both male and female MCA villagers, including those with names. Zombie villagers are separate. A taglock still identifies the individual for personal magic. Use a Taglock Kit on a modded bed at the sleeper’s registered respawn block. Crouch to collect your own sample.

## Changing settings in game

Open **Mods → Witchery → Config**. Use **Client** for the HUD, glyphs, glint, JEI and trap opacity. **General** covers integrations and recipes. **World** includes Chronicle, rituals, creatures and world generation. General settings are available at the title screen or in a private game. World rules unlock only in a private single-player world. Multiplayer clients can edit their own client preferences.

Search within a tab by setting name or key. Hover for details. Click a setting’s name to restore its default, or use **Reset page** to restore only the visible results. Use a vertical bar between list entries, keeping item metadata such as `witchery:ingredient,46` together. Fix any red values before saving. **Cancel** or Escape discards the draft. Reload the world for recipe and generation changes, and restart Minecraft after changing mod integrations.

## Server settings and removal

The `[chronicle]` group in the world’s `serverconfig/witchery-server.toml` has four switches, all enabled by default. `enabled` governs the progression system, `nightEvents` controls the watch and its alternate objectives, `worldEncounters` allows personal opt-in patrols and boss summons, and `exileCharacters` controls the RPG profile lookup. Disabling the RPG switch selects separate standalone progress. Switching it back restores access to the slot profiles.

For a quick rollback, disable progression and restart the server. The mod and its registered items stay installed. To remove only the optional overlay, stop the instance, remove the single quest file and the `config/openloader/data/witchery_chronicle` folder, then restart. To roll back the mod itself, restore the backed-up instance and world together.
