package art.arcane.witchery.chronicle;

import art.arcane.witchery.item.GuideBookPages.Page;
import net.minecraft.network.chat.Component;

import java.util.List;

import static art.arcane.witchery.chronicle.ChronicleRules.*;
import static art.arcane.witchery.chronicle.Specializations.*;

/** Read-only reference. Build the route pages from the same definitions as the live grimoire. */
public final class PathGuide {
    private PathGuide() {}

    public static void append(List<Page> pages) {
        pages.add(page("The fourth rank", "Choose one vow after your branch. It affects every path cast in that study.",
                Vow.SOLITUDE.title + " • " + Vow.SOLITUDE.text,
                Vow.KINSHIP.title + " • " + Vow.KINSHIP.text));
        pages.add(page("The fifth rank", "Choose one technique from your branch. It fires on a path cast. The vow changes only the base branch boon or recovery.",
                "Techniques that hinder foes reach up to six hostile mobs within eight blocks. They spare bosses, tame animals and allies."));
        pages.add(page("The sixth rank", Mastery.TWIN.title + " • " + Mastery.TWIN.text,
                Mastery.LIVING.title + " • " + Mastery.LIVING.text,
                "Living Art works at full training. Its timer follows the character across all studies."));
        for (Path path : Path.values()) {
            var left = Branch.forPath(path, 0);
            var right = Branch.forPath(path, 1);
            StringBuilder steps = new StringBuilder();
            for (int i = 2; i <= MAX_RANK; i++) {
                if (i > 2) steps.append(" / ");
                steps.append(path.threshold(i));
            }
            String advice = switch (path) {
                case HEDGE -> "Only timed potion effects from bottled cauldron brews qualify. No lingering clouds, taglocks or rituals.";
                case HUNTER -> "Use a Witchery handbow with bolts. Branch perks require successful hits against hostile mobs.";
                case VAMPIRE -> "First become a vampire. Gaining blood at full capacity gives no credit or perks.";
                case WOLF -> "Become a werewolf. Shift and defeat hostiles. Kill perks use one 15s timer.";
                case NECROMANCER -> "Raise undead by brew or cauldron, or bind spirits in a Spectral Stone and release them. Aim a Necromantic Stone at a foe. Rally helps up to two undead at R1, then one more per rank to five. For Shadow, keep sight of a foe within 24 blocks, also visible within 10 blocks of a minion.";
                case DEMONOLOGIST -> "Trade with a demon or bind an imp using a signed contract. Give your imp shiny gifts to reach 20 affection. A powered imp refuses spells. Completing a trade, signing ownership or casting a contract with your imp counts as one study deed.";
                case DREAMER -> "Return from the Dream once before training. Draw projectile symbols with a Mystic Branch. You must pay full infusion cost before any refund.";
            };
            pages.add(page(path.title, "RPG level " + path.level + " in Craft to Exile 2. " + path.task + ".",
                    "Total deeds for ranks 2 to 6\n" + steps,
                    "R1 • " + path.gift, "R2 • " + path.practice(),
                    "R3 • " + left.title + " or " + right.title + ". Read the next two pages before choosing.", advice));
            pages.add(branch(left));
            pages.add(branch(right));
        }
    }

    public static void appendExpeditions(List<Page> pages) {
        pages.add(page("Soul Reliquary", "At night, make a small white ritual circle. Offer an Attuned Stone, Congealed Spirit, Spectral Dust, a bone, an ender pearl and a gold ingot. Supply 2,000 altar power.",
                "As a Necromancer, sneak-use the empty reliquary on your own bound undead. Use it on clear ground to release it. Keep the seal safe. Mortal Coil keeps ticking."));
        pages.add(page("Gravewatch", "Combine Lucid Thread, Spectral Dust, a soul lantern, polished blackstone, a bone block and a gold ingot. Place near an altar.",
                "Use a loaded Spectral Stone once per rank. Each spirit unlocks one upgrade. Power is drawn over time. Costs rise from 500 to 2,000, 8,000, 32,000 and 128,000.",
                "Stay within 64 blocks. Use to inspect. Power with redstone to pause."));
        pages.add(page("Lucid Thread", "Drink the Brew of Sleeping. Travel 96 blocks from where you arrive, gather Somnian Cotton, or sneak-use a wild spirit with an empty hand. Each earns one thread.",
                "Slay your own Nightmare for two more. Each task pays once per sleep. Wake to collect your thread in the waking world."));
        pages.add(page("Mirror Charts", "Defeat the Reflection. Use a chart in the cleared room to challenge a champion. Stay there and win within five minutes. The exit remains open.",
                "Read the chart before committing. Sneak-use spends a Lucid Thread to change its affixes. Move out of violet rings within two seconds."));
        pages.add(page("Making charts", "Start with paper, glass and a Lucid Thread. Add an amethyst shard for Blood. For Ash, add blaze powder and a Prism Shard instead.",
                "For the Veil, add an eye of ender, one more thread and three Prism Shards. Victory brings 2, 4 or 8 shards, a focus and sigils. The Veil also yields a Glass Heart."));
        pages.add(page("Living bark", "Combine Lucid Thread, a Whiff of Magic, a vine, an oak sapling and honeycomb. Wear the Bark Belt. Use a graft near an altar.",
                "Spend 500 power, then 1,200 and a Prism Shard, then 2,400 and three shards. Gain one capacity per graft. Stand still on land to regrow a piece every 4, 3 or 2 seconds. Grass and mycelium still help."));
    }

    public static void appendWorkshop(List<Page> pages) {
        pages.add(page("Two worktables", "Add a stick, hay bale and copper ingot to a crafting table for the Broomwright’s Bench. Use a stick, amethyst shard and gold ingot for the Wandmaker’s Table.",
                "Insert an Enchanted Broom or Mystic Branch, then a matching part. Fit or swap it. The old part comes back on the right. Clear that slot to use the minus buttons."));
        pages.add(page("Koboldite crafters", "Leash an adult Hobgoblin with empty hands. Sneak and use a supply bundle. Repeat up to four times with the same kind. Leave it leashed to work.",
                "Sneak-use with an empty hand for progress or goods. Sneak-use shears to reclaim goods and unused bundles. Only the customer can collect."));
        pages.add(page("Pack a lunch", "Each bundle takes bread and two supplies. Gravel and raw copper make a smith’s order for rivets. An oak log and honeycomb yield resin.",
                "Sand and an amethyst shard yield Moon Glass. String and a vine yield Thorn Silk. Check your recipe book after receiving materials."));
        pages.add(page("Workshop training", "Each worker learns each trade separately. Orders take 20 seconds, then 15 after four deliveries and 10 after twelve. Masters give three materials instead of two.",
                "Each bundle also yields an iron nugget, Wood Ash, gypsum or string. Try making chains, torches, sea lanterns and leads."));
        pages.add(page("Unlocking sockets", "Shaft and grip start open. Craft a Twine Binding with a Goblin Rivet, Thorn Silk, string and a slimeball. Apply it to open the brush or core.",
                "Add a Prism Setting to open the charm or tip. Combine Amber Resin, Moon Glass, a Koboldite Nugget, Lucid Thread and a Prism Shard. Both upgrades stay with that tool."));
        pages.add(page("Flying styles", "Gale favors long journeys. Hare takes off quickly. Summit climbs high. Swallow corners tightly.",
                "Choose Anchor to hover, Crab to strafe, Otter to skim water or Kestrel to dive with the back key. Sneak-use an empty main hand on a parked broom to pack it up."));
        pages.add(page("Charmed flights", "Owlsight brings night vision. Sentinel marks visible foes. Gleaner collects nearby items. Down gives six seconds of Slow Falling on dismount.",
                "Try Summit, Anchor and Down to explore cliffs. Cross rivers with Gale, Otter and Owlsight. Parts work alongside the owl familiar and Soaring."));
        pages.add(page("Draw your way", "A Mystic Branch normally reads strokes of seven degrees. Swift reads four and Steady reads eleven. Compass follows the stronger axis. Mirror reverses horizontal strokes.",
                "Hold Use and draw with your gaze. Release to cast. Infusion, Worship and spell knowledge still matter."));
        pages.add(page("Choose a core", "Comet spends one extra charge for faster bolts. Stillwater slows bolts to save one charge per four. Neither tunes curses. Dreamer refunds use the amount paid.",
                "Balm cuts the food cost of Episkey and stops its nausea. Alembic reduces the cost of valid urn spells to a minimum of four."));
        pages.add(page("Finish the wand", "Tracker outlines enemies. Rime slows them. Both need direct hits on ordinary hostile mobs. Lodestone adds four blocks to Accio’s pickup radius. Warden doubles Protego and Flagrate reach.",
                "Try Compass, Stillwater and Lodestone on salvage trips. Swift, Comet and Rime suit pursuits."));
        pages.add(page("The field ledger", "Open your Field Grimoire and press Ledger. Search a section or scroll to turn pages. Hover over an entry for its requirements.",
                "Field notes and Mastery journal track " + FieldNotes.GOALS.size() + " goals together. Search for Reward in each section to claim a finished chapter."));
        pages.add(page("A place to gather", "Lay three smooth stone across the bottom row. Place a campfire between two amethyst shards and a brick above it.",
                "Use the grimoire on this Hearth. Link other stations the same way within 16 blocks. A redstone signal pauses work."));
        pages.add(page("A witch’s duties", "Bind a familiar, fulfil a witch’s request and choose a duty in Coven. A Warden needs only a linked Hearth.",
                "Supply bread through Homestead. Put an altar in range. Each witch needs one provision and up to 50 altar power each minute. Stay within 32 blocks."));
        pages.add(page("Council of six", "Promote the circle after 2, 6, 12, 24 and 40 paid shifts. Add recruits as your household grows. Choose a doctrine at rank 3.",
                "For a larger garden take Nature. Shadow saves power, Moon favours expeditions and Flame gives haste. Two gold ingots change the choice."));
        pages.add(page("The Witching Post", "Leash an adult hobgoblin near your linked Post. Collect your own orders in Homestead. Ask workers to sort supplies, gather, tend the altar, build or repair.",
                "An experienced smith can process koboldite. Check each entry for its required station and materials."));
        pages.add(page("Moonlit research", "Complete a rite. Bring a book to your Arcane Library. In Ritual study learn a seal. At night a linked Observatory lets you study the current phase early.",
                "Spend redstone to prepare one seal. Finish a rite within 32 blocks to invoke it. Failed rituals leave the seal intact."));
        pages.add(page("The second thread", "Prepare one offensive hex with a blank poppet. It works on regular hostile mobs for twelve hits.",
                "Sew a protective charm separately. For a species trace arm a vial and strike a monster with a glass bottle in your inventory."));
        pages.add(page("Shared burdens", "At eight trust teach a companion one of two specialties. Give orders through Familiar or its wheel. The Spirit Well charges a collar to heal a wounded pet.",
                "At twelve trust a Nether Star buys one soul anchor. Use the familiar calling rite after a rescue."));
        pages.add(page("The travelling host", "A Necromancer can pack up to six eligible troops with empty reliquaries, then deploy them on clear, level ground.",
                "A diamond and blank seal at a Binding Chamber replace a lost key. The old one stops working. The Mortal Coil keeps ticking."));
        pages.add(page("Officers of bone", "Choose a formation. At a Soul Forge the nearest bound undead can learn a role. Each costs command and iron.",
                "Veterans with six kills can wear bone plate. At sixteen kills two diamonds buy one emergency reconstruction."));
        pages.add(page("A living mantle", "Wear chest armour at a Soul Forge. Choose one of nine linings. Stand still to charge Living Bark. Other linings answer different deeds.",
                "Fill the shield and feed it amethyst to cultivate a stronger layer. Changing the lining loses that growth."));
        pages.add(page("Blood and oath", "Vampires and werewolves choose a calling at rank 3. Hunt in wolf form to build rage. Vampires spend blood to invoke their gift.",
                "Demonologists sign at a Binding Chamber. A boon incurs debt. Pay by offering or negotiation. After three payments renegotiate your terms."));
        pages.add(page("Following an omen", "Enable Nights. Pick up an optional World event in the Overworld. Visit its marked site before completing it for a bonus. Look ahead at the Observatory.",
                "Earn standing with seven factions. Exchange goods at five standing and pay less at twenty-five."));
        pages.add(page("Through the glass", "Pick a guide at the Spirit Well before sleeping. Fulfil its goal and wake safely for bonus thread. Try an endurance trial in Torment.",
                "At a Mirror Nexus spend a diamond and Lucid Thread to plot a circuit. Choose each fight inside a cleared room. Stand in the gold ring to break its seal."));
        pages.add(page("The last council", "Complete a three-stage circuit, seal eight chapters and raise the coven to rank six. Enable patrols.",
                "Bring a Prism Shard to the Nexus on three different nights. Defeat the Chancellor, Judge and Sister to earn the Crown of the Three."));
        pages.add(page("Flight and glyphs", "Mount your broom. Open Flight and glyphs to choose a passenger seat or cargo. Recall an empty broom at a linked landing pad.",
                "Learn a bolt by casting it. Inscribe a slot, then hold your wand still for six ticks and release. For paired signs hold twenty ticks."));
        pages.add(page("Glass and ash", "At night offer a Quartz Sphere, gold ingot and Happenstance Oil in a medium ritual circle. Supply 2,000 power.",
                "Use your Field Grimoire on the crystal ball. An ordinary reading still costs 500. Scry with a Taglock or Bound Waystone."));
        pages.add(page("A guest at midnight", "After the rite, invite Baba Yaga on an Overworld night. Bring pumpkin pie and 500 altar power. Stay close.",
                "In 90 seconds, give her one each of amethyst shard, honeycomb and packed ice. You can also learn from a friendly prediction."));
        pages.add(page("Baba’s lessons", "With Glass, weave iron, owl rescue or treasure for a Lucid Thread and 500 power. A linked Observatory halves that cost. Finish a pending omen first.",
                "Wax seals one curse. Frost lets you break Leonard’s next tithe within ten minutes."));
        pages.add(page("Paired brews", "Add nether wart to a boiling full Witches’ Cauldron. Use fermented spider eye before a reagent to invert. Use gunpowder for splash.",
                "Amethyst shard reveals enemies and counters Baba’s briars. Invert to lose pursuit while crouching still."));
        pages.add(page("Wax and ice", "Honeycomb blocks one boss curse. Invert to mend your familiar and up to five bound undead.",
                "Packed ice slows targets and breaks a tithe. Invert for a mantle that puts you out and hastens you when you burn."));
        pages.add(page("Leonard’s tithe", "Summon him with nether wart, Tear of the Goddess, Diamond Vapour, diamond, nether star and a Witch’s Hat. Allow 14,840 power without circles.",
                "Leave his blue ring or he feeds. Splash Rimeglass or enter with a vision to break his shield for six seconds."));
        pages.add(page("Leonard’s urn", "Load splash brews. Choose a numbered well. Sneak-use the urn with a Mystic Branch in your off hand, or draw the well’s sign. Both spend infusion.",
                "Merge a basic urn into yours for another well. Learn techniques at the glass and bind Kindred near a Binding Chamber."));
        appendOaths(pages);
    }

    // Append new pages so existing numeric bookmarks keep their meaning.
    private static void appendOaths(List<Page> pages) {
        pages.add(page("Greater paths", "Open the Field Grimoire, then Ledger and Greater paths. You can also carry the book and use /witcherypaths.",
                "Aim at a target before opening the menu. You can still change your Talents separately.",
                "Train your study to rank three and take an oath. Choose one reward at each rank after that. Pass your branch trial to unlock the final choice."));
        pages.add(page("A wand of your own", "Use the Wandmaker’s Table. Start with a grip. Twine Binding makes room for a core or a tip. A Prism Setting lets you carry both.",
                "In Flight and glyphs give each working its own learned slot. Hold for one second. A short cast keeps the original spell.",
                "Bring two infusion per working. Allow three seconds between uses. Cores require rank two in their school. You can borrow tips from other schools."));
        for (var path : Path.values()) {
            var lines = new java.util.ArrayList<String>();
            for (var choice : Oath.values()) if (choice.path == path && choice.rank == 3)
                lines.add(choice.label + " trial • " + OathBook.proof(choice));
            for (var part : Oath.values()) if (part.path == path && part.rank <= 0)
                lines.add(part.label + " • " + part.hint);
            pages.add(page(path.title + " workings", lines.toArray(String[]::new)));
        }
        pages.add(page("Seal a school", "Find the Mastery journal in the Ledger. Cast a school’s core and either tip, swear either oath, pass that trial and choose a final talent.",
                "Opening the journal checks your old oaths and trials. Cast both workings again if they are missing. Equipping them alone earns no credit.",
                "Search for Reward to claim one Lucid Thread and three bottles of enchanting per school."));
        pages.add(page("Body and profession", "Your study selects your profession. You can keep one physical oath active alongside it.",
                "A vampire or werewolf must first acquire the matching condition. A Lich must begin mortal and bring an echo shard to a Soul Forge.",
                "Releasing the oath leaves an existing curse intact. Changing a higher choice preserves the body."));
        pages.add(page("Releasing an oath", "Leave combat and settle commitments. Bring an amethyst shard. To leave Lich, bring a golden apple to a Soul Forge.",
                "Choose Release twice within eight seconds. You lose this choice and its dependants. Training, trials and earned seals remain.",
                "For a different rank five or six reward, release only that rank. Keep your rank three oath."));
    }

    private static Page branch(Branch branch) {
        return page(branch.title, branch.path.title + " • Rank 3",
                branch.boon + " for 12s. Suffer " + branch.cost + " for 6s.",
                "Witchery perk • " + branch.perk(),
                "At rank 5 choose one", branch.left.title + " • " + branch.left.text, branch.left.perk(),
                branch.right.title + " • " + branch.right.text, branch.right.perk());
    }

    private static Page page(String title, String... lines) {
        return new Page(Component.literal(title), java.util.Arrays.stream(lines).<Component>map(Component::literal).toList());
    }
}
