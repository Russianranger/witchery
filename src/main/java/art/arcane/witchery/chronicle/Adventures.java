package art.arcane.witchery.chronicle;

import art.arcane.witchery.registry.WitcheryItems;
import art.arcane.witchery.world.MirrorTravel;
import art.arcane.witchery.world.WitcheryDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.ItemHandlerHelper;

import static art.arcane.witchery.chronicle.ChronicleRules.Deed;
import static art.arcane.witchery.chronicle.EstateStation.Kind.*;
import static art.arcane.witchery.item.WitcheryIngredient.*;

final class Adventures {
    enum Court {
        HUNTERS("Witch hunters", Deed.UNDEAD, Items.ARROW, Items.SPECTRAL_ARROW),
        COVENS("Covens", Deed.RITE, Items.GLASS_BOTTLE, Items.EXPERIENCE_BOTTLE),
        VAMPIRES("Vampire courts", Deed.FEED, Items.REDSTONE, Items.GOLDEN_CARROT),
        PACKS("Wolf packs", Deed.WOLF, Items.BONE, Items.RABBIT_HIDE),
        INFERNAL("Infernal houses", Deed.INFERNAL, Items.QUARTZ, Items.BLAZE_POWDER),
        SPIRITS("Spirit courts", Deed.DREAM, Items.FEATHER, Items.PHANTOM_MEMBRANE),
        CLANS("Hobgoblin clans", null, Items.COPPER_INGOT, Items.AMETHYST_SHARD);
        final String title;
        final Deed deed;
        final Item offer, reward;
        Court(String title, Deed deed, Item offer, Item reward) {
            this.title = title; this.deed = deed; this.offer = offer; this.reward = reward;
        }
    }
    enum Omen {
        CURSE("Village curse", Deed.UNDEAD, 4, Court.HUNTERS),
        DEN("Vampire den", Deed.HUNT, 8, Court.VAMPIRES),
        BLIGHT("Blighted farm", Deed.HERB, 6, Court.COVENS),
        TRAVELLER("Travelling merchant", null, 3, Court.INFERNAL),
        CAMP("Hobgoblin camp", null, 4, Court.CLANS),
        BREACH("Spirit breach", Deed.DREAM, 1, Court.SPIRITS),
        RIVAL("Rival circle", Deed.RITE, 1, Court.COVENS),
        ECLIPSE("The eclipse", null, 1, Court.PACKS);
        final String title;
        final Deed deed;
        final int goal;
        final Court sponsor;
        Omen(String title, Deed deed, int goal, Court sponsor) {
            this.title = title; this.deed = deed; this.goal = goal; this.sponsor = sponsor;
        }
        static Omen on(long day) {
            return values()[FieldRules.omen(day)];
        }
    }
    static final String[] LEGENDS = {"The Crimson Chancellor", "The Ashen Judge", "The Last Sister"};
    static final String[] ROOMS = {"Thorn gallery", "Drowned cloister", "Hall of cinders", "Frozen reliquary", "Broken chapel"};

    static int rep(Chronicle b, Court court) { return b.data.getInt("rep_" + court); }
    static void earn(Chronicle b, Court court, int count) {
        int value = Math.min(100, rep(b, court) + count);
        b.data.putInt("rep_" + court, value);
        if (value >= 5) FieldNotes.mark(b, "friend" + court);
    }
    static boolean running(Chronicle b) {
        return b.watching() && b.data.contains("omenStart") && b.data.getLong("omenStart") == b.day();
    }
    static void deed(Chronicle b, Deed deed) {
        if (b.player.isCreative()) return;
        if (deed == Deed.HUNT && b.player.level().dimension() == WitcheryDimensions.TORMENT
                && b.remaining("ordealEnd") > 0 && MirrorChart.enabled(b.player)) {
            b.data.putInt("ordealKills", Math.min(3, b.data.getInt("ordealKills") + 1));
        }
        LocalAffairs.deed(b, deed);
        for (var court : Court.values()) if (deed == court.deed) earn(b, court, 1);
        if (running(b) && Omen.on(b.day()).deed == deed) progress(b);
    }
    static void progress(Chronicle b) {
        if (!running(b)) return;
        Omen omen = Omen.on(b.day());
        int score = b.data.getInt("omenScore") + 1;
        b.data.putInt("omenScore", score);
        if (score >= omen.goal) {
            b.data.remove("omenStart");
            b.data.putLong("omenWon", b.day());
            earn(b, omen.sponsor, 5);
            FieldNotes.mark(b, "omen");
            FieldNotes.mark(b, "win" + omen);
            reward(b, omen.sponsor.reward, 3);
            if (b.data.getBoolean("omenBlessing")) reward(b, WitcheryItems.LUCID_THREAD.get(), 1);
            b.notifyPlayer(omen.title + " resolved • +5 " + omen.sponsor.title);
        }
    }
    static void reward(Chronicle b, Item item, int amount) {
        ItemHandlerHelper.giveItemToPlayer(b.player, new ItemStack(item, amount));
    }

    static void page(Ledger l) {
        var b = l.b;
        var d = b.data;
        switch (l.section) {
            case ENVOYS -> {
                l.note("Court privileges", "50 • sponsor a local commission. 75 • receive a bonus Lucid Thread. 100 • claim a named banner once.");
                for (var court : Court.values()) {
                    int rep = rep(b, court);
                    int fee = rep >= 25 ? 1 : 2;
                    l.row("Standard of the " + court.title, "100 standing • one named banner per court and character",
                            "standard" + court, rep >= 100 && !d.getBoolean("banner" + court) && !l.p.isCreative(), () -> {
                                d.putBoolean("banner" + court, true);
                                var banner = new ItemStack(switch (court) {
                                    case HUNTERS -> Items.WHITE_BANNER;
                                    case COVENS -> Items.PURPLE_BANNER;
                                    case VAMPIRES -> Items.RED_BANNER;
                                    case PACKS -> Items.GRAY_BANNER;
                                    case INFERNAL -> Items.BLACK_BANNER;
                                    case SPIRITS -> Items.CYAN_BANNER;
                                    case CLANS -> Items.ORANGE_BANNER;
                                });
                                banner.setHoverName(net.minecraft.network.chat.Component.literal("Standard of the " + court.title));
                                ItemHandlerHelper.giveItemToPlayer(l.p, banner);
                            });
                    l.row(court.title + " • " + rep + "/100", "At 5 standing trade " + fee + " "
                            + court.offer.getDescription().getString() + " for " + court.reward.getDescription().getString()
                            + " • earn with " + (court.deed == null ? "foreman collections" : court.deed),
                            "trade" + court, rep >= 5 && b.remaining("courtWait" + court) == 0, () -> {
                                if (!l.pay(court.offer, fee)) return;
                                d.putLong("courtWait" + court, b.clock() + 600);
                                l.give(court.reward, 1);
                                l.mark("envoy");
                            });
                }
            }
            case OMENS -> {
                l.note("Local affairs • see the index", "Find a second job by a farm, village, bell or hobgoblin. These change with your surroundings.");
                var omen = Omen.on(b.day());
                boolean awake = running(b), won = d.contains("omenWon") && d.getLong("omenWon") >= b.day();
                String task = omen == Omen.ECLIPSE ? "Slay the Eclipse champion at night"
                        : omen.deed == null ? "Deliver " + omen.sponsor.offer.getDescription().getString() : omen.deed.name();
                l.row(omen.title + (won ? " • completed" : awake ? " • " + d.getInt("omenScore") + "/" + omen.goal : " • accept"),
                        "Enable Nights • " + task + " × " + omen.goal + " before dawn", "accept" + b.day(),
                        b.watching() && !awake && !won && !l.p.isCreative() && l.p.level().dimension() == Level.OVERWORLD, () -> {
                            d.putLong("omenStart", b.day());
                            d.putInt("omenScore", 0);
                            Crossroads.locate(b);
                        });
                if (awake && d.contains("omenSite")) l.note("Optional omen site • " + BlockPos.of(d.getLong("omenSite")).toShortString(),
                        d.getBoolean("omenBlessing") ? "Blessed • finish for a bonus thread" : "Walk into the sparks before completing your goal");
                if (omen == Omen.ECLIPSE) challenge(l, 0, awake);
                else if (omen.deed == null) l.row("Deliver one", task, "offer" + b.day(), awake, () -> {
                    if (l.pay(omen.sponsor.offer, 1)) progress(b);
                });
                if (Homestead.linked(b, OBSERVATORY)) {
                    for (int i = 1; i < 8; i++) l.note("In " + i + " days", Omen.on(b.day() + i).title);
                }
            }
            case REALMS -> realms(l);
            case FINALS -> {
                l.note("The final coven", "R6 + all 8 seals + complete a Mirror circuit • then challenge each foe on a different night.");
                boolean prepared = Homestead.rank(b) >= 6 && b.stage() >= 8 && d.getBoolean("circuit");
                for (int i = 1; i <= 3; i++) challenge(l, i, prepared && (i == 1 || d.getBoolean("legend" + (i - 1))));
                l.row("Crown of the Three", "Win all three trials • invoke resistance and luck for 90s • 10 min recovery",
                        "crown", d.getBoolean("legend3") && b.remaining("crownWait") == 0, () -> {
                            d.putLong("crownWait", b.clock() + 12000);
                            PathPerks.give(l.p, net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 90);
                            PathPerks.give(l.p, net.minecraft.world.effect.MobEffects.LUCK, 90);
                            l.mark("crown");
                        });
            }
            default -> { }
        }
    }

    /** The listed level of an Eclipse champion, number 0, or of a legend. */
    static int gate(int number) { return number == 0 ? 40 : 80; }

    static void challenge(Ledger l, int number, boolean unlocked) {
        var b = l.b;
        int gate = gate(number);
        boolean paid = b.data.contains("legendDay") && b.day() <= b.data.getLong("legendDay");
        boolean eligible = Encounters.active(b) && b.character.level() >= gate && !paid
                && Math.floorMod(b.time(), 24000) < 22000 && b.stage() >= 3;
        boolean finalTrial = number != 0;
        l.row(finalTrial ? LEGENDS[number - 1] : "Call Eclipse champion", "Patrols • 3 seals • night" + (b.character.inPack() ? " • Lv " + gate : "")
                        + (finalTrial ? " • near Nexus • 1 Prism Shard" : " • free"),
                "legend" + number, unlocked && eligible && (!finalTrial || Homestead.linked(b, MIRROR_NEXUS)
                        && l.count(WitcheryItems.PRISM_SHARD.get()) > 0), () -> {
                    BlockPos origin = l.p.blockPosition();
                    var level = l.p.serverLevel();
                    for (int attempt = 0; attempt < 32; attempt++) {
                        double angle = attempt * 2.4;
                        var pos = origin.offset((int) (Math.sin(angle) * 10), attempt % 5 - 2, (int) (Math.cos(angle) * 10));
                        if (!level.hasChunksAt(pos.offset(-1, -1, -1), pos.offset(1, 2, 1))
                                || !level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(l.p, pos)) continue;
                        var foe = Encounters.spawnAt(b, Faction.values()[Math.max(0, number - 1)], true, pos);
                        if (foe == null) continue;
                        foe.legend(number);
                        b.data.putLong("legendDay", b.day());
                        if (finalTrial) l.pay(WitcheryItems.PRISM_SHARD.get(), 1);
                        return;
                    }
                    l.result = "No safe ground. Try a clearing.";
                });
    }

    static void realms(Ledger l) {
        var b = l.b;
        var d = b.data;
        var p = l.p;
        int depth = d.getInt("depth");
        l.row("Chart a Mirror circuit", "Nexus" + (b.character.inPack() ? " • level 80" : "") + " • 1 Lucid Thread and 1 diamond • three branching fights",
                "chart", depth == 0 && Homestead.linked(b, MIRROR_NEXUS) && b.character.level() >= 80
                        && l.count(Items.DIAMOND) > 0, () -> {
                    if (!l.pay(WitcheryItems.LUCID_THREAD.get(), 1) || !l.pay(Items.DIAMOND, 1)) return;
                    d.putInt("seed", p.getRandom().nextInt());
                    d.putInt("depth", 1);
                    l.mark("chart");
                });
        if (depth >= 1 && depth <= 3) {
            int seed = d.getInt("seed");
            boolean clue = d.getBoolean("routeClue");
            int first = d.getInt("firstRoom");
            if (depth == 3 && first >= 1 && first <= ROOMS.length)
                l.note("Echo • " + ROOMS[first - 1], "Your first victory removes its matching secondary hazard. The room’s own hazard always remains.");
            if (clue) l.note("Route clue", "The third door spends your clue only on successful entry.");
            for (int i = 0; i < (clue ? 3 : 2); i++) {
                boolean extra = i == 2;
                int theme = Math.floorMod(seed + 3 * depth + i, ROOMS.length);
                int mask = RouteRules.mask(theme, depth, first);
                int finalMask = mask;
                StringBuilder names = new StringBuilder("Cleared Mirror room");
                for (var affix : MirrorChart.Affix.values()) if ((mask & affix.bit()) != 0) names.append(" • ").append(affix.title);
                l.row((extra ? "Clue • " : "") + "Stage " + depth + " • " + ROOMS[theme], names.toString(), "door" + seed + "_" + depth + "_" + theme,
                        p.level().dimension() == WitcheryDimensions.MIRROR && MirrorChart.enabled(p)
                                && b.character.level() >= 80, () -> {
                            var room = MirrorTravel.clearedRoom(p);
                            if (room == null || !MirrorChart.deploy(b, room, depth, finalMask, theme)) {
                                l.result = "Clear the Mirror room and finish any active trial.";
                            } else if (extra) d.remove("routeClue");
                        });
            }
        }
        Beyond.page(l);
        l.note("Spirit paths", "Choose a guide before sleeping. Finish their task and wake for two bonus threads.");
        for (var task : DreamBounties.Task.values()) {
            l.row((task.name().equals(d.getString("guide")) ? "★ " : "") + task.title,
                    "Spirit Well • 1 feather • replaces your next dream goal", "guide" + task, Homestead.linked(b, SPIRIT_WELL), () -> {
                        if (l.pay(Items.FEATHER, 1)) d.putString("guide", task.name());
                    });
        }
        boolean torment = p.level().dimension() == WitcheryDimensions.TORMENT;
        boolean bargain = d.getBoolean("ordealBargain");
        if (b.remaining("ordealEnd") > 0 && !bargain && !d.getString("patron").isBlank() && d.getInt("debt") < OathBook.debtLimit(d)
                && d.getInt("ordealKills") < 3 && torment)
            l.row("Patron • borrow a kill", "One binding debt now, even if you fail. The survival timer stays unchanged.",
                    "borrow" + d.getLong("ordealEnd"), true, () -> {
                        d.putInt("debt", d.getInt("debt") + 1);
                        d.putBoolean("ordealBargain", true);
                    });
        if (b.remaining("ordealEnd") > 0) l.note("Endurance • " + d.getInt("ordealKills") + (bargain ? "/2" : "/3"),
                "Survive until 180s remain • " + b.remaining("ordealEnd") + "s left");
        l.row("Torment • endurance", "Survive two minutes and defeat 3 hostiles before five minutes pass.", "torment",
                torment && MirrorChart.enabled(p) && b.remaining("ordealEnd") == 0 && b.remaining("ordealWait") == 0, () -> {
                    d.remove("ordealStart");
                    d.putInt("ordealKills", 0);
                    d.putLong("ordealEnd", b.clock() + 6000);
                });
    }

    static void cleared(Chronicle b, int trial, int theme, int legend) {
        var d = b.data;
        if (trial > 0) {
            FieldNotes.mark(b, "mirror" + trial);
            if (theme < 0 || trial != d.getInt("depth")) return;
            FieldNotes.mark(b, "room" + theme);
            FieldNotes.mark(b, "depth" + trial);
            if (trial == 1) d.putInt("firstRoom", theme + 1);
            d.putInt("seed", d.getInt("seed") * 31 + theme);
            d.putInt("depth", trial == 3 ? 0 : trial + 1);
            if (trial == 3) {
                d.putBoolean("circuit", true);
                d.remove("firstRoom");
                if (!b.character.inPack()) d.putBoolean("routeClue", true);
                d.putInt("laps", Math.min(1000000, d.getInt("laps") + 1));
                d.remove("ascent");
                d.remove("corrupt");
                reward(b, WitcheryItems.LUCID_THREAD.get(), 4);
                b.notifyPlayer("Circuit complete • four Lucid Threads");
            }
        } else if (legend == 0 && Omen.on(b.day()) == Omen.ECLIPSE) progress(b);
        else if (legend > 0) {
            d.putBoolean("legend" + legend, true);
            FieldNotes.mark(b, "legend" + legend);
            reward(b, WitcheryItems.PRISM_SHARD.get(), 2 * legend);
            b.notifyPlayer(LEGENDS[legend - 1] + " defeated");
        }
    }
    static void migrateTrial(Chronicle b) {
        var d = b.data;
        if (d.contains("ordealStart") && d.contains("ordealEnd")) {
            d.putInt("ordealKills", Math.max(0, Math.min(3, b.count(Deed.HUNT) - d.getInt("ordealStart"))));
            d.remove("ordealStart");
        }
    }
    static void clearTrial(net.minecraft.nbt.CompoundTag data) {
        data.remove("ordealEnd");
        data.remove("ordealStart");
        data.remove("ordealKills");
        data.remove("ordealBargain");
    }
    static void tick(Chronicle b) {
        var d = b.data;
        if (b.watching() && b.player.level().dimension() == Level.OVERWORLD
                && (!d.contains("omenSeen") || d.getLong("omenSeen") < b.day())) {
            d.putLong("omenSeen", b.day());
            b.notifyPlayer(Omen.on(b.day()).title + " • opt in under Ledger → World events.");
        }
        Crossroads.visit(b);
        if (!d.contains("ordealEnd")) return;
        migrateTrial(b);
        int left = b.remaining("ordealEnd");
        if (left == 0 || b.player.level().dimension() != WitcheryDimensions.TORMENT || !MirrorChart.enabled(b.player)) {
            clearTrial(d);
        } else if (left <= 180 && d.getInt("ordealKills") >= (d.getBoolean("ordealBargain") ? 2 : 3)) {
            clearTrial(d);
            d.putLong("ordealWait", b.clock() + 12000);
            FieldNotes.mark(b, "endure");
            reward(b, DEMON_HEART.item(), 1);
            d.putBoolean("routeClue", true);
            b.notifyPlayer("Torment endured • Demon Heart and a Mirror clue");
        }
    }
}
