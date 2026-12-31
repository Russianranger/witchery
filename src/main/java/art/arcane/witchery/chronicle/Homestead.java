package art.arcane.witchery.chronicle;

import art.arcane.witchery.entity.CovenWitch;
import art.arcane.witchery.entity.Hobgoblin;
import art.arcane.witchery.entity.WitchBroom;
import art.arcane.witchery.power.AltarPower;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.items.ItemHandlerHelper;

import static art.arcane.witchery.chronicle.EstateStation.Kind.*;
import static art.arcane.witchery.item.WitcheryIngredient.*;

final class Homestead {
    enum Duty {
        HERBALIST(GREENHOUSE), ALCHEMIST(GREENHOUSE), HEXWEAVER(ARCANE_LIBRARY), MEDIUM(SPIRIT_WELL),
        RITUALIST(GRAND_ALTAR), SEER(OBSERVATORY), WARDEN(COVENANT_HEARTH), BEASTKEEPER(ENCHANTED_GRANARY);
        final EstateStation.Kind station;
        Duty(EstateStation.Kind station) { this.station = station; }
        Item goods() {
            return switch (this) {
                case HERBALIST -> MANDRAKE_ROOT.item();
                case ALCHEMIST -> MUTANDIS.item();
                case HEXWEAVER -> Items.STRING;
                case MEDIUM -> SPECTRAL_DUST.item();
                case RITUALIST -> GYPSUM.item();
                case SEER -> Items.AMETHYST_SHARD;
                case WARDEN -> Items.IRON_NUGGET;
                case BEASTKEEPER -> Items.RABBIT_HIDE;
            };
        }
    }
    static final String[] DOCTRINES = {"Nature", "Shadow", "Moon", "Flame"};
    static final String[] FAVOURS = {"Greenhouse double harvest", "Cheaper work shifts", "Double expedition goods", "Haste during shifts"};
    static final String[] TRAITS = {"Patient", "Curious", "Bold", "Devoted"};
    static final int[] SHIFTS = {0, 2, 6, 12, 24, 40};
    static int rank(Chronicle b) { return Math.max(1, Math.min(6, b.data.getInt("circleRank"))); }
    static String dimension(Chronicle b) { return b.player.level().dimension().location().toString(); }

    static boolean linked(Chronicle b, EstateStation.Kind kind) {
        var level = b.player.serverLevel();
        if (!dimension(b).equals(b.data.getString("homeDim")) || !b.data.contains(kind.id())
                || rank(b) < kind.rank) return false;
        var pos = BlockPos.of(b.data.getLong(kind.id()));
        if (!pos.closerToCenterThan(b.player.position(), 32) || !level.hasChunkAt(pos)
                || level.hasNeighborSignal(pos) || !level.getBlockState(pos).is(kind.block())) return false;
        return kind == COVENANT_HEARTH || linked(b, COVENANT_HEARTH)
                && pos.closerThan(BlockPos.of(b.data.getLong(COVENANT_HEARTH.id())), 16);
    }

    static String link(Chronicle b, EstateStation.Kind kind, BlockPos pos) {
        if (rank(b) < kind.rank) return "Requires coven rank " + kind.rank;
        if (kind == COVENANT_HEARTH) {
            if (!dimension(b).equals(b.data.getString("homeDim"))) {
                for (var part : EstateStation.Kind.values()) b.data.remove(part.id());
            }
            b.data.putString("homeDim", dimension(b));
        } else if (!linked(b, COVENANT_HEARTH)
                || !pos.closerThan(BlockPos.of(b.data.getLong(COVENANT_HEARTH.id())), 16)) {
            return "Use the grimoire on a Hearth first. Build within 16 blocks.";
        }
        b.data.putLong(kind.id(), pos.asLong());
        FieldNotes.mark(b, kind.id());
        return kind.title() + " linked • Ledger → Homestead";
    }

    static void page(Ledger l) {
        var b = l.b;
        var d = b.data;
        var p = l.p;
        boolean home = linked(b, COVENANT_HEARTH);
        int size = CovenWitch.covenSize(p), rank = rank(b), shifts = d.getInt("shifts");
        if (l.section == Ledger.Section.COUNCIL) {
            if (rank < 6) {
                int need = rank < 3 ? 1 : rank - 1;
                l.row("Coven " + rank + " → " + (rank + 1) + " • " + rank + " emeralds",
                        "Home • " + size + "/" + need + " witches • " + shifts + "/" + SHIFTS[rank] + " shifts",
                        "rank" + rank, home && size >= need && shifts >= SHIFTS[rank], () -> {
                            if (!l.pay(Items.EMERALD, rank)) return;
                            d.putInt("circleRank", rank + 1);
                            l.mark("rank" + (rank + 1));
                        });
            } else l.note("Coven rank 6", "Elders gain one extra good each shift.");
            for (int i = 0; i < DOCTRINES.length; i++) {
                var doctrine = DOCTRINES[i];
                boolean active = doctrine.equals(d.getString("doctrine"));
                l.row((active ? "★ " : "") + doctrine, "Rank 3 • " + FAVOURS[i] + " • 2 gold ingots", "oath" + doctrine,
                        home && rank >= 3 && !active, () -> {
                            if (l.pay(Items.GOLD_INGOT, 2)) {
                                d.putString("doctrine", doctrine);
                                l.mark("doctrine");
                            }
                        });
            }
            if (size == 0) l.note("Recruit a witch", "Bind a familiar, then complete a wild coven witch’s request.");
            for (int i = 0; i < size; i++) member(l, CovenWitch.memberName(p, i), i, home);
            return;
        }
        Gravewatch.dashboard(l);
        int food = d.getInt("provisions");
        boolean granary = linked(b, ENCHANTED_GRANARY);
        int amount = granary ? 8 : 4;
        l.row("Store bread • " + food + " provisions", "One loaf for " + amount + " shifts • one shift per minute per worker",
                "bread", home && food + amount <= (granary ? 128 : 32), () -> {
                    if (l.pay(Items.BREAD, 1)) d.putInt("provisions", food + amount);
                });
        boolean bin = d.getBoolean("storeGoods");
        int price = 50 - (linked(b, GRAND_ALTAR) ? 10 : 0) - ("Shadow".equals(d.getString("doctrine")) ? 10 : 0);
        String status = !home ? "Return to your Hearth" : food == 0 ? "Out of provisions"
                : p.level().hasNeighborSignal(BlockPos.of(d.getLong(COVENANT_HEARTH.id()))) ? "Paused by redstone"
                : "Next shift in " + b.remaining("nextShift") + "s";
        l.row(bin ? "Store goods at Hearth" : "Deliver to inventory", status + " • " + price +
                        " power per worker. Toggle storage. Bins reserve 8 free spaces per shift.", "stock" + bin, home,
                () -> d.putBoolean("storeGoods", !bin));
        for (var duty : Duty.values()) {
            String key = "goods_" + duty;
            int qty = d.getInt(key);
            if (qty > 0) l.row("Collect • " + duty + " " + qty + "/64", duty.goods().getDescription().getString(),
                    key + qty, home, () -> { d.remove(key); l.give(duty.goods(), qty); });
        }
        boolean reserve = d.getBoolean("reserve");
        l.row("Power priority • " + (reserve ? "Defence" : "Labour"),
                "Switch priority. Defence keeps the last 500 power for wards.", "priority" + reserve, home,
                () -> d.putBoolean("reserve", !reserve));
        l.row("Foreman • collect commissions", "Witching Post • own orders within 16 blocks", "foreman", linked(b, WITCHING_POST), () -> {
            int batches = 0;
            for (var worker : p.serverLevel().getEntitiesOfClass(Hobgoblin.class, p.getBoundingBox().inflate(16),
                    w -> w.isAlive() && w.distanceToSqr(p) <= 256)) batches += worker.orders.collect(p);
            if (batches > 0) {
                l.mark("foreman");
                Adventures.earn(b, Adventures.Court.CLANS, batches);
            }
            l.result = "Collected " + batches + " bundles";
        });
        ClanWork.page(l);
        l.row("Recall personal broom", "Landing pad • nearest empty broom placed by you within 32 blocks", "recall",
                linked(b, BROOM_LANDING_PAD), () -> {
                    var brooms = p.serverLevel().getEntitiesOfClass(WitchBroom.class, new AABB(p.blockPosition()).inflate(32),
                            w -> w.isAlive() && !w.isVehicle() && !w.isPassenger() && w.distanceToSqr(p) <= 1024
                                    && w.getPersistentData().hasUUID("BroomKeeper")
                                    && w.getPersistentData().getUUID("BroomKeeper").equals(p.getUUID())
                                    && p.level().mayInteract(p, w.blockPosition()));
                    var broom = brooms.stream().min(java.util.Comparator.comparingDouble(w -> w.distanceToSqr(p))).orElse(null);
                    if (broom == null) { l.result = "No eligible broom"; return; }
                    var stack = broom.getPickResult();
                    broom.discard();
                    ItemHandlerHelper.giveItemToPlayer(p, stack);
                    l.mark("broomRecall");
                });
        for (var part : EstateStation.Kind.values()) l.note((linked(b, part) ? "✓ " : "R" + part.rank + " ") + part.title(),
                part.use + " Use the book on the block to link it.");
    }

    private static int trait(String name) { return Math.floorMod(name.hashCode(), 4); }
    private static CompoundTag worker(Chronicle b, String name) { return b.data.getCompound("staff_" + name); }
    private static Duty duty(CompoundTag member) {
        for (var job : Duty.values()) if (job.name().equals(member.getString("duty"))) return job;
        return null;
    }
    private static void member(Ledger l, String name, int index, boolean home) {
        var b = l.b;
        var m = worker(b, name);
        var current = duty(m);
        String id = index + "_" + java.util.UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        int trust = m.getInt("loyalty"), xp = m.getInt("xp");
        boolean away = m.contains("returns");
        l.note(name + " • " + TRAITS[trait(name)], "Loyalty " + trust + "/12 • Skill " + xp + "/24 • " + (away ? "On expedition" : current == null ? "Unassigned" : current.name()));
        l.row("Call " + name, "One provision • loyalty 3 • stand near a cauldron for brewing help",
                id + "_call", home && !away && trust >= 3 && b.data.getInt("provisions") > 0 && b.remaining("callWait") == 0, () -> {
                    if (!CovenWitch.recallMember(l.p, index)) { l.result = "No space nearby"; return; }
                    b.data.putInt("provisions", b.data.getInt("provisions") - 1);
                    b.data.putLong("callWait", b.clock() + 1200);
                });
        for (var job : Duty.values()) {
            l.row(name + " • " + job, job.station.title() + " • " + job.goods().getDescription().getString(),
                    id + "_" + job, home && !away && job != current && linked(b, job.station), () -> {
                        m.putString("duty", job.name());
                        b.data.put("staff_" + name, m);
                        l.mark("employ");
                    });
        }
        l.row(away ? "Welcome " + name : "Send " + name + " scouting",
                away ? "Returns in " + Math.max(0, (m.getLong("returns") - b.clock()) / 20) + "s • collect spoils"
                        : "Loyalty 3 • 1 compass • away 5 minutes", id + "_away" + away,
                home && (away ? b.clock() >= m.getLong("returns") : trust >= 3), () -> {
                    if (!away) {
                        if (l.pay(Items.COMPASS, 1)) m.putLong("returns", b.clock() + 6000);
                    } else {
                        m.remove("returns");
                        l.give(trait(name) == 2 ? KOBOLDITE_DUST.item() : SPECTRAL_DUST.item(),
                                "Moon".equals(b.data.getString("doctrine")) ? 4 : 2);
                        l.mark("scout");
                    }
                });
    }

    static void work(Chronicle b) {
        var d = b.data;
        if (b.remaining("nextShift") > 0 || d.getInt("provisions") < 1 || !linked(b, COVENANT_HEARTH)) return;
        var p = b.player;
        int count = CovenWitch.covenSize(p);
        if (count < 1) return;
        if (art.arcane.witchery.world.DreamTravel.isSpiritWalking(p)) return;
        var altar = AltarPower.nearest(p.serverLevel(), BlockPos.of(d.getLong(COVENANT_HEARTH.id())));
        if (altar == null) return;
        String doctrine = d.getString("doctrine");
        int cost = 50 - (linked(b, GRAND_ALTAR) ? 10 : 0) - ("Shadow".equals(doctrine) ? 10 : 0);
        int reserve = d.getBoolean("reserve") ? 500 : 0;
        int offset = Math.floorMod(d.getInt("priority"), count);
        for (int i = 0; i < count && d.getInt("provisions") > 0; i++) {
            String name = CovenWitch.memberName(p, (offset + i) % count);
            var m = worker(b, name);
            var job = duty(m);
            if (job == null || (d.getBoolean("storeGoods") && d.getInt("goods_" + job) > 56)
                    || m.contains("returns") || !linked(b, job.station) || altar.power() < cost + reserve
                    || !altar.consumePower(cost)) continue;
            d.putLong("nextShift", b.clock() + 1200);
            d.putInt("priority", (offset + i + 1) % count);
            d.putInt("provisions", d.getInt("provisions") - 1);
            d.putInt("shifts", Math.min(1000000, d.getInt("shifts") + 1));
            int xp = Math.min(24, m.getInt("xp") + (linked(b, ARCANE_LIBRARY) || trait(name) == 1 ? 2 : 1));
            m.putInt("xp", xp);
            m.putInt("loyalty", Math.min(12, m.getInt("loyalty") + (trait(name) == 3 ? 2 : 1)));
            int amount = 1 + (xp >= 12 ? 1 : 0) + (rank(b) == 6 ? 1 : 0);
            if (trait(name) == 0 && xp == 24) amount++;
            if ("Nature".equals(doctrine) && job.station == GREENHOUSE) amount *= 2;
            if (d.getBoolean("storeGoods")) d.putInt("goods_" + job, d.getInt("goods_" + job) + amount);
            else ItemHandlerHelper.giveItemToPlayer(p, new net.minecraft.world.item.ItemStack(job.goods(), amount));
            if (job == Duty.WARDEN) PathPerks.give(p, MobEffects.DAMAGE_RESISTANCE, 15);
            if (job == Duty.BEASTKEEPER) {
                var pet = art.arcane.witchery.familiar.FamiliarBinding.nearby(p);
                if (pet != null) OracleBrew.restore(pet, 6);
            }
            if ("Flame".equals(doctrine)) PathPerks.give(p, MobEffects.DIG_SPEED, 20);
            LocalAffairs.shift(b, job);
            FieldNotes.mark(b, "work");
        }
    }
}
