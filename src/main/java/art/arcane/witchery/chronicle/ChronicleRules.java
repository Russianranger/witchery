package art.arcane.witchery.chronicle;

import java.util.Locale;

/** Stable keys are used for saves. Enum ordinals are only used for paging the current client. */
public final class ChronicleRules {
    private ChronicleRules() {}

    public enum Deed {
        HERB, RITE, HUNT, UNDEAD, INFERNAL, DREAM, FEED, WOLF, NIGHT, BIND, END;

        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final int MAX_RANK = 6;
    // Cumulative deeds. Keep the first two thresholds identical to Chronicle 3.
    private static final int[] TRAINING = {0, 1, 3, 6, 10, 15};
    private static final int[] RECOVERY_SECONDS = {90, 75, 60, 57, 54, 51};

    public enum Path {
        HEDGE("Hedge Witch", 1, Deed.HERB, "Harvest fully grown witch crops", "Cleanse poison and reveal the nearest mature witch crop."),
        HUNTER("Witch Hunter", 10, Deed.HUNT, "Defeat hostile creatures", "Expose nearby hostiles and dispel blindness."),
        VAMPIRE("Vampire", 20, Deed.FEED, "Drink blood while below capacity", "Slip from sight and sense nearby living prey. Requires vampirism."),
        WOLF("Werewolf", 20, Deed.WOLF, "Hunt hostiles while transformed", "Rally nearby tamed wolves and sprint together. Requires lycanthropy."),
        NECROMANCER("Necromancer", 30, Deed.UNDEAD, "Kill undead or let nearby bound undead kill foes", "Slow undead and rally your own within 16 blocks for 25% healing."),
        DEMONOLOGIST("Demonologist", 40, Deed.INFERNAL, "Defeat Nether foes or demons, trade with a demon or sign imp deals", "Smother flames and shelter yourself from fire."),
        DREAMER("Dream Walker", 50, Deed.DREAM, "Return safely from the Dream", "Fall gently, see at night and illuminate hidden foes.");

        public final String title, task, gift;
        public final int level;
        public final Deed deed;

        Path(String title, int level, Deed deed, String task, String gift) {
            this.title = title;
            this.level = level;
            this.deed = deed;
            this.task = task;
            this.gift = gift;
        }

        public boolean available(int current, int vampire, int wolf, boolean visitedDream) {
            return current >= level && switch (this) {
                case VAMPIRE -> vampire > 0;
                case WOLF -> wolf > 0;
                case DREAMER -> visitedDream;
                default -> true;
            };
        }

        public int threshold(int rank) {
            int base = this == DREAMER ? 1 : this == HEDGE || this == HUNTER ? 5 : 3;
            return base * TRAINING[rank - 1];
        }

        public int rank(int xp) {
            for (int rank = MAX_RANK; rank > 1; rank--) if (xp >= threshold(rank)) return rank;
            return 1;
        }

        public String practice() {
            return switch (this) {
                case HEDGE -> "Also clear hunger.";
                case HUNTER -> "Also clear darkness.";
                case VAMPIRE -> "Also see in the dark for 20s.";
                case WOLF -> "Also heal each nearby pet wolf by two hearts.";
                case NECROMANCER -> "Weaken snared undead for 6s. Fighting minions trigger a shared Shadow hit every 4s.";
                case DEMONOLOGIST -> "Shield a nearby familiar from fire for 15s. Demon trades cost 10% less.";
                case DREAMER -> "Also clear nausea.";
            };
        }
    }

    public enum Gift {
        CAT("Cat", 0, "A watchful cat marks nearby enemies and clears bad luck."),
        TOAD("Toad", 0, "A brewing companion purges hunger and poison, then finds ripe herbs."),
        OWL("Owl", 0, "A scouting owl spots dropped items and softens your landing."),
        RAVEN("Raven", 4, "Trace nearby undead and recover the trail of dropped items."),
        SNAKE("Snake", 8, "Shed poison and slow nearby arthropods."),
        WOLF("Wolf", 12, "Hurry forward with your familiar and track hostile creatures."),
        IMP("Imp", 16, "Borrow a miner’s haste and fire resistance for a short time.");

        public final String title, description;
        public final int bond;
        Gift(String title, int bond, String description) {
            this.title = title;
            this.bond = bond;
            this.description = description;
        }

        public boolean usable(String species, int trust) {
            return name().equals(species) || (bond > 0 && !species.isEmpty() && trust >= bond);
        }
    }

    public enum Moon {
        BLOOD("A trail points to nearby undead.", "Blood moon", "Hunt the restless dead", Deed.UNDEAD, 3),
        PACK("After the first kill, sprint for bursts of speed.", "The wild hunt", "Hunt hostiles under the moon", Deed.HUNT, 5),
        BLIGHT("Harvest once to shed poison on each pulse.", "Blighted fields", "Save mature witch crops", Deed.HERB, 4),
        TRIAL("Crouch to trace a nearby circle heart.", "Witch trial", "Complete a circle rite", Deed.RITE, 1),
        RIFT("After one kill, pulses douse you in the Nether.", "Infernal breach", "Defeat Nether foes or demons", Deed.INFERNAL, 3),
        GHOSTS("The presence of undead grants night vision.", "Haunted roads", "Lay the dead to rest", Deed.UNDEAD, 4),
        COVEN("Stay close to shield your bound familiar.", "The rival coven", "Complete circle rites", Deed.RITE, 2),
        HARVEST("Crouch to trace nearby ripe witch crops.", "Silver harvest", "Gather mature witch crops", Deed.HERB, 6);

        public final String omen, title, task;
        public final Deed deed;
        public final int goal;

        Moon(String omen, String title, String task, Deed deed, int goal) {
            this.omen = omen;
            this.title = title;
            this.task = task;
            this.deed = deed;
            this.goal = goal;
        }

        public static Moon on(long day) { return values()[Math.floorMod(day, values().length)]; }
    }

    public enum Chapter {
        ROOTS("The witch’s garden", 1, Deed.HERB, 3, "Break three mature witch crops. Belladonna, garlic and mandrake all count."),
        CHALK("Chalk and flame", 10, Deed.RITE, 1, "Power an altar and complete a circle rite."),
        MOON("Moonlit trials", 20, Deed.NIGHT, 1, "Resolve one night event. You can remain mortal."),
        COVEN("A trusted companion", 30, Deed.BIND, 1, "Open this book near any bound familiar. Charms summon tame pets for the binding rite."),
        FIRE("Through fire", 40, Deed.INFERNAL, 5, "Hunt hostiles in the Nether or defeat summoned demons."),
        DREAM("The sleeping bell", 50, Deed.DREAM, 1, "Visit the Dream and wake safely. Take an Icy Needle."),
        VEIL("Beyond the veil", 65, Deed.END, 1, "Reach the End on this character."),
        ELDER("Elder of the coven", 80, Deed.NIGHT, 6, "Complete six night events. Earn the elder’s shorter gift cooldown.");

        public final String title, task;
        public final int level, goal;
        public final Deed deed;

        public Deed objective(boolean nights) { return deed == Deed.NIGHT && !nights ? Deed.RITE : deed; }

        public int required(boolean nights) {
            if (nights || deed != Deed.NIGHT) return goal;
            return this == MOON ? 3 : 12;
        }

        public String instructions(boolean nights) {
            if (nights || deed != Deed.NIGHT) return task;
            return "Night events are disabled. Complete " + required(false) + " circle rites in total.";
        }

        Chapter(String title, int level, Deed deed, int goal, String task) {
            this.title = title;
            this.level = level;
            this.deed = deed;
            this.goal = goal;
            this.task = task;
        }
    }

    public static boolean isNight(long time) {
        int tick = Math.floorMod(time, 24000);
        return tick >= 13000 && tick < 23000;
    }

    public static boolean canEnter(long time, long previous) {
        return isNight(time) && Math.floorDiv(time, 24000) > previous;
    }

    public static int bondRank(int xp) { return xp >= 16 ? 3 : xp >= 4 ? 2 : 1; }
    public static int cooldown(int rank, int seals) {
        // Sealing each pair of chapters shortens both recovery times. The final pair grants four seconds.
        int bonus = seals >= Chapter.values().length ? 10 : 2 * (seals / 2);
        return 20 * (RECOVERY_SECONDS[rank - 1] - bonus);
    }
}
