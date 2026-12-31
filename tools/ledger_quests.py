"""Single catalogue for both editions' Field Notes and the optional Craft to Exile 2 chapter files."""
import argparse
from pathlib import Path
import json
import re

ROOT = Path(__file__).resolve().parents[1]
RESOURCES = ROOT / "src/main/resources"
DATA = RESOURCES / "data/witchery"
CHAPTERS = ROOT / "pack/cte2-2.1.4/config/ftbquests/quests/chapters"
chapters = []


def chapter(slug, title, icon, total):
    chapters.append((slug, title, icon, total, []))


def goal(key, title, detail, trigger=""):
    chapters[-1][-1].append((key, title, detail, trigger))


def carry(*items):
    for item in items:
        name = item.replace("_", " ").title()
        goal("carry_" + item, name, "Carry " + name + " in your main inventory after opening the Field Grimoire.", "item:" + item)


def milestones(deed, task, *counts):
    for n in counts:
        goal(deed + str(n), f"{task} × {n}", f"{task} {n} times on one character.", f"deed:{deed}:{n}")


def link(*stations):
    for station in stations:
        name = station.replace("_", " ").title()
        goal(station, name, "Use a Field Grimoire on your " + name + " at the homestead.")


chapter("garden", "The Witch’s Garden", "wheat", 12)
carry("book_herbology", "belladonna_flower", "mandrake_root", "wolfsbane_flower", "mutandis", "wormwood_leaf")
milestones("herb", "Harvest a mature witch crop", 1, 10, 25, 75)
link("greenhouse")
goal("harvest", "A second harvest", "Plant a greenhouse sample under Apothecary and collect it after three minutes.")

chapter("alchemy", "Alchemy and Brewing", "brewing_stand", 15)
carry("book_collecting_fumes", "book_distilling", "book_brews_and_infusions", "foul_fume", "whiff_of_magic",
      "breath_of_the_goddess", "hint_of_rebirth", "oil_of_vitriol", "mutandis_extremis", "ender_dew")
for key, ingredient in zip(("ROOTWALK", "MOTH", "STONE", "BOG", "HUNTER"),
                           ("mandrake root", "belladonna", "wormwood", "ender dew", "graveyard dust")):
    goal("brew" + key, "Brew " + key.title(), "At the Greenhouse, bottle an infusion with " + ingredient + " in Apothecary.")

chapter("circles", "Circle Magic", "redstone", 15)
carry("book_circle_magic", "altar")
milestones("rite", "Complete a circle rite", 1, 5, 12)
link("arcane_library")
for seal in "AMPLIFICATION EXPANSION PERSISTENCE CONSERVATION CONCEALMENT SACRIFICE BINDING ECHO".split():
    goal("study" + seal, "Study " + seal.title(), "Bring a book to the Arcane Library. Study this seal in Ritual study.")
goal("modifier", "A rite with a twist", "Prepare a learned seal using redstone, then complete a rite nearby.")

chapter("bond", "The Familiar Bond", "cod", 12)
carry("raven_charm", "snake_charm", "imp_charm", "wolf_charm")
milestones("bind", "Record a familiar bond", 1)
for n in (4, 8, 12, 16):
    goal("trust" + str(n), f"Trust {n}", f"Reach trust {n} with a summoned familiar through harvesting, hunts or rites.", f"trust:{n}")
goal("order", "A clear instruction", "Give an order to a summoned familiar in the ledger.")
goal("skill", "A companion’s calling", "Teach a familiar a specialty at trust 8.")
goal("collar", "Spirit collar", "Charge a spirit collar at your Spirit Well.")

chapter("coven", "Building a Coven", "campfire", 15)
link("covenant_hearth", "enchanted_granary", "grand_altar", "observatory", "spirit_well", "binding_chamber")
goal("employ", "A trusted hand", "Recruit a witch and assign a duty in Coven.")
goal("work", "A fair shift", "Provide bread, a linked workplace and altar power for a completed shift.")
for n in range(2, 7):
    goal("rank" + str(n), f"Coven rank {n}", "Meet the roster and work requirements shown in Coven, then promote your circle.")
goal("doctrine", "A shared purpose", "Choose a doctrine after reaching coven rank 3.")
goal("scout", "Safe return", "Send a loyal witch scouting, then claim the expedition spoils.")

chapter("artificer", "The Artificer’s Workshop", "crafting_table", 18)
carry("broom", "flying_ointment", "enchanted_broom", "mysticbranch", "broom_bench", "wand_table", "twine_binding", "prism_setting")
link("broom_landing_pad")
for socket in ("shaft", "brush", "charm", "grip", "core", "tip"):
    goal("fit_" + socket, "Fit a " + socket, "Carry a tool with an installed " + socket + " in your main inventory.", "fit:" + socket)
goal("broomRecall", "Homeward bound", "Recall your unoccupied broom at a landing pad.")
goal("learnGlyph", "First glyph", "Cast a Mystic Branch symbol by hand to record it.")
goal("pairedSign", "Paired signs", "Invoke a pair of compatible glyphs.")

chapter("clans", "The Hobgoblin Clans", "copper_ingot", 12)
carry("smith_bundle", "forester_bundle", "glass_bundle", "weaver_bundle", "goblin_rivet", "amber_resin", "moon_glass", "thorn_silk", "koboldite_dust")
link("witching_post")
goal("foreman", "The foreman", "Use the Witching Post to collect completed work nearby.")
goal("friendCLANS", "Clan friend", "Collect five batches through your foreman.")

chapter("dominion", "Dominion of the Dead", "skeleton_skull", 15)
carry("spectral_dust", "graveyard_dust", "gravewatch", "soul_reliquary")
milestones("undead", "Defeat hostile undead", 1, 10, 30, 60)
link("soul_forge")
goal("seal", "One soul, one seal", "Capture an eligible bound undead with an empty Soul Reliquary.")
goal("pack", "Travelling crypt", "Use Pack host with free reliquaries near your bound undead.")
goal("formation", "Close ranks", "Select a formation under Undead host.")
goal("promote", "A veteran", "Promote your nearest bound undead at the Soul Forge.")
goal("ward", "Another face of defence", "Sneak-use a catalyst such as quartz on your Gravewatch.")
goal("friendHUNTERS", "Hunter’s mark", "Earn five Witch Hunter standing by killing undead.")

chapter("contracts", "Infernal Bargains", "blaze_powder", 15)
carry("demon_heart", "infernal_blood", "book_conjuration_and_fetishes")
milestones("infernal", "Defeat demons or Nether enemies", 1, 5, 15, 30, 60)
goal("trade", "A private agreement", "Conclude a demon trade or imp deal as a Demonologist.")
goal("pact", "Put it in writing", "Pledge to a patron at the Binding Chamber.")
goal("invoke", "Call in a favour", "Invoke your patron. Each use creates a debt.")
goal("repay", "Settle accounts", "Pay one debt by offering or trade.")
goal("friendINFERNAL", "An audience below", "Earn five Infernal standing.")
goal("endure", "Unbroken", "Complete the endurance trial inside Torment.")
goal("winTRAVELLER", "Meet the traveller", "Accept and complete the travelling merchant event.")

chapter("blood_moon", "Blood and Moon", "redstone_block", 20)
carry("warm_blood", "silver_dust", "wolfaltar", "silver_bolt")
for deed, name, path, court in (("feed", "Feed below capacity", "VAMPIRE", "VAMPIRES"),
                                ("wolf", "Hunt while transformed", "WOLF", "PACKS")):
    milestones(deed, name, 1, 5, 10, 25, 45)
    goal("calling" + path, "Choose a " + path.title() + " calling", "Reach rank 3 and choose a calling under Blood and moon.")
    goal("trigger" + path, "Embrace the " + path.title(), "Trigger your calling on a monster while able to spend blood or rage.")
    goal("friend" + court, "Allies of the " + court.title(), "Reach five standing with this faction.")

chapter("dream", "The Spirit World", "phantom_membrane", 15)
carry("icy_needle", "lucid_thread", "charm_of_disrupted_dreams")
milestones("dream", "Wake safely from the Dream", 1, 3, 6)
for task, goal_text in (("PILGRIMAGE", "Walk 96 blocks from your arrival"), ("WHISPER", "Sneak-greet a spirit empty-handed"),
                        ("NIGHTMARE", "Defeat your Nightmare"), ("COTTON", "Gather Somnian Cotton")):
    goal("dream" + task, task.title(), goal_text + " and wake safely.")
    goal("guided" + task, "Guided " + task.title(), "Select this goal at the Spirit Well before sleep. " + goal_text + " and wake.")
goal("friendSPIRITS", "Beyond the veil", "Earn five standing with the Spirit Courts.")

chapter("mirror", "Beyond the Looking Glass", "amethyst_shard", 20)
carry("blood_chart", "ash_chart", "veil_chart", "prism_shard", "glass_heart", "blood_sigil", "ash_sigil", "veil_sigil")
link("mirror_nexus")
goal("chart", "Plot a circuit", "Spend a diamond and Lucid Thread at the Mirror Nexus.")
for n in (1, 2, 3):
    goal("mirror" + str(n), f"Mirror tier {n}", f"Win a tier {n} Mirror trial in a cleared room.")
    goal("depth" + str(n), f"Circuit stage {n}", "Defeat the chosen branch champion to advance your circuit.")
for n, name in enumerate(["Thorn gallery", "Drowned cloister", "Hall of cinders", "Frozen reliquary"]):
    goal("room" + str(n), name, "Choose the " + name + " in a circuit and defeat its champion.")

chapter("legends", "The Witches’ Endgame", "nether_star", 15)
goal("room4", "Broken chapel", "Defeat the champion of the Broken chapel in a Mirror circuit.")
milestones("night", "Resolve a lunar challenge", 3, 6, 12)
goal("omen", "An ill omen", "Complete any optional World event.")
goal("winECLIPSE", "Total eclipse", "Defeat the Eclipse champion during its World event.")
goal("envoy", "An ambassador", "Exchange goods with one of the seven factions.")
goal("poppet", "A dozen stitches", "Prepare a hex with a blank poppet after one completed rite.")
goal("hex", "A thread pulled tight", "Trigger your offensive hex on a monster.")
goal("lining", "Living armour", "Fit a living lining to chest armour at the Soul Forge.")
goal("grow", "A second skin", "Recharge a lining to full and cultivate its next tier.")
for n, name in enumerate(("Crimson Chancellor", "Ashen Judge", "Last Sister"), 1):
    goal("legend" + str(n), name, "Call this legendary champion at the Mirror Nexus and win before dawn.")
goal("crown", "Crown of the Three", "Invoke the Crown after overcoming all three champions.")


chapter("glass", "Glass and Ash", "amethyst_shard", 15)
goal("findGlass", "Clouded glass", "Use the Field Grimoire on a placed crystal ball.")
goal("inviteBaba", "A guest at midnight", "Invite Baba Yaga at the glass on an Overworld night with pumpkin pie and 500 altar power.")
for key, reagent in (("SIGHT", "an amethyst shard"), ("WAX", "honeycomb"), ("RIME", "packed ice")):
    goal("lesson_" + key, "Lesson of " + key.title(), "Give your friendly Baba Yaga " + reagent + " by hand.")
goal("drinkGlass", "A second sight", "Drink a cauldron brew made with amethyst, honeycomb, packed ice or an inversion of these.")
goal("weaveOmen", "A borrowed future", "With no pending reading, weave a personal fortune at the glass using a Lucid Thread.")
goal("pressWax", "An unbroken seal", "Press honeycomb into a protective seal at the crystal ball.")
goal("traceTithe", "Cold warning", "Trace Leonard’s tithe at the glass with packed ice.")
goal("breakTithe", "The debt refused", "Stand inside Leonard’s tithe with your vision active to shatter his soul shield.")
goal("carry_urn", "An infernal prize", "Carry Leonard’s Urn in your inventory.", "item:leonardsurn")
goal("urnArt", "A change of style", "Select a new urn discipline at the crystal ball.")
goal("urnShot", "A spell in a bottle", "Cast a splash brew from a filled urn with paid infusion.")
goal("urnPact", "Kindred pact", "Learn all three lessons, link a Binding Chamber, carry an upgraded urn and offer a Demon Heart at the glass.")
goal("urnChorus", "In harmony", "Equip Kindred. Cast from two different wells within six seconds to trigger the chorus.")


# Append only. Existing FTB IDs and prize keys depend on chapter and goal order.
chapter("crossroads", "At the Crossroads", "bell", 24)
for key, title, text in (
        ("sewn", "Stitches", "Sew a field charm."),
        ("pannier", "Cargo manifest", "Stow a plain stack on your broom."),
        ("flyHarvest", "Low pass", "Harvest a mature crop with a fitted broom."),
        ("invokePet", "A familiar voice", "Invoke a companion’s species ability."),
        ("friendCOVENS", "Circle of friends", "Reach five standing with Covens."),
        ("stillHour", "Still Hour", "Prepare Still Hour at a crystal ball after learning Frost."),
        ("shelter", "Before sunrise", "Land a direct Rimeglass splash on a zombie villager."),
        ("frostRim", "A careful measure", "Frost a cauldron rim with a bottle of Rimeglass."),
        ("localOrder", "Local knowledge", "Finish an assignment under Local affairs.")):
    goal(key, title, text)
for key in ("FARM", "FORESTRY", "SORT", "BREW", "TEND", "EXCAVATE", "MASONRY", "REPAIR", "ALLOY"):
    goal("job" + key, "Foreman • " + key.title(), "Finish the " + key.lower() + " assignment at the Witching Post.")
for key, title in zip(("CURSE", "DEN", "BLIGHT", "CAMP", "BREACH", "RIVAL"),
                      ("Village curse", "Vampire den", "Blighted farm", "Hobgoblin camp", "Spirit breach", "Rival circle")):
    goal("win" + key, title, "Accept and finish the " + title.lower() + " event before dawn.")


# Append only. The position of each chapter and task forms its published FTB ID.
rules = (ROOT / "src/main/java/art/arcane/witchery/chronicle/ChronicleRules.java").read_text()
catalogue = (ROOT / "src/main/java/art/arcane/witchery/chronicle/Oath.java").read_text()
for school, icon in (
    ("HEDGE", "golden_hoe"), ("HUNTER", "crossbow"), ("VAMPIRE", "redstone"),
    ("WOLF", "bone"), ("NECROMANCER", "ender_pearl"), ("DEMONOLOGIST", "blaze_powder"),
    ("DREAMER", "amethyst_shard"),
):
    title = re.search(r'\b' + school + r'\("([^"]+)"', rules)[1]
    parts = re.findall(r'\(Path\.' + school + r', null, (-?\d+), "([^"]+)"', catalogue)
    (core,) = [name for tier, name in parts if tier == "0"]
    first, second = [name for tier, name in parts if tier == "3"]
    left, right = [name for tier, name in parts if tier == "-1"]
    chapter("mastery_" + school.lower(), title + " mastery", icon, 5)
    prefix = "mastery_" + school + "_"
    goal(prefix + "core", core, f"Reach rank two. Fit the {core}, assign a long cast under Flight and glyphs, then use it successfully.")
    goal(prefix + "oath", "Choose a calling", f"At rank three choose {first} or {second} in Greater paths. Either counts.")
    goal(prefix + "tip", "A second working", f"Complete a wand working with the {left} or {right}. A tip can be used across schools.")
    goal(prefix + "trial", "Prove your oath", "Read the trial in Greater paths and complete it for your current branch.")
    goal(prefix + "master", title + " master", "Choose a rank six talent for the branch you proved. Claim your reward in the Mastery journal.")


def resources():
    paths = {}
    index = []
    unique = set()
    def quote(s):
        return json.dumps(s, ensure_ascii=False)
    for num, (slug, chapter_name, icon, size, goals) in enumerate(chapters, 1):
        if len(goals) != size:
            raise ValueError(slug)
        name = "witchery_" + slug
        lines = ['{', f'\tfilename: "{name}"', '\tgroup: "5F2CCE8075FCC994"',
                 f'\ticon: "minecraft:{icon}"', f'\tid: "65AB{num:04X}00000000"',
                 f'\torder_index: {41 + num}', '\tquest_links: [ ]', '\tquests: [']
        for i, (key, title, text, trigger) in enumerate(goals, 1):
            low = key.lower()
            if low in unique or not re.fullmatch(r"[a-z_0-9]+", low):
                raise ValueError(f"Bad key {key}")
            unique.add(low)
            if trigger.startswith("item:") and not (RESOURCES / "assets/witchery/models/item" / (trigger[5:] + ".json")).exists():
                raise ValueError(trigger)
            index.append(dict(chapter=chapter_name, key=key, title=title, text=text, trigger=trigger))
            paths[DATA / "advancements/chronicle/ledger" / (low + ".json")] = '{ "criteria": { "sealed": { "trigger": "minecraft:impossible" } } }\n'
            item = "witchery:" + trigger[5:] if trigger.startswith("item:") else "minecraft:" + icon
            lines.extend(['\t\t{', f'\t\t\tdescription: [{quote(text)}]',
                          f'\t\t\ticon: "{item}"', f'\t\t\tid: "65AB{num:04X}0001{i:04X}"',
                          '\t\t\ttasks: [{', f'\t\t\t\tadvancement: "witchery:chronicle/ledger/{low}"',
                          '\t\t\t\tcriterion: ""', f'\t\t\t\tid: "65AB{num:04X}0002{i:04X}"',
                          '\t\t\t\ttype: "advancement"', '\t\t\t}]', f'\t\t\ttitle: {quote(title)}',
                          f'\t\t\tx: {(i-1)%5*2.0:.2f}d', f'\t\t\ty: {(i-1)//5*2.0:.2f}d', '\t\t}'])
        lines.extend(['\t]', f'\ttitle: "Witchery • {chapter_name}"', '}', ''])
        paths[CHAPTERS / (name + ".snbt")] = "\n".join(lines)
    if len(index) != 273:
        raise ValueError("Unexpected field note count")
    paths[DATA / "ledger/goals.json"] = json.dumps(index, indent=2, ensure_ascii=False) + "\n"
    return paths


def validate(write=False):
    result = []
    for file, content in resources().items():
        if write:
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_text(content, encoding="utf-8")
        elif not file.exists() or file.read_text(encoding="utf-8") != content:
            raise ValueError(f"Outdated {file}, run python3 tools/ledger_quests.py --write")
        if file.is_relative_to(RESOURCES):
            result.append(file.relative_to(RESOURCES).as_posix())
    ids = [key for path in CHAPTERS.glob("witchery*.snbt") for key in re.findall(r'\bid: "([A-F0-9]{16})"', path.read_text(encoding="utf-8"))]
    if len(ids) != len(set(ids)) or len(ids) != 642:
        raise ValueError("Expected 24 unique chapters, 309 quests and 309 tasks")
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write", action="store_true")
    validate(parser.parse_args().write)
    print("Checked 273 field notes and 22 chapters.")
