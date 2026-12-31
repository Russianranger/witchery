package art.arcane.witchery.chronicle;

import art.arcane.witchery.entity.Hobgoblin;
import art.arcane.witchery.power.AltarPower;
import art.arcane.witchery.workshop.Commission;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;

import static art.arcane.witchery.chronicle.EstateStation.Kind.*;
import static art.arcane.witchery.item.WitcheryIngredient.*;

/** Paid, on-demand work. Uses the keeper's own stock and facilities, never inventories or terrain in other claims. */
final class ClanWork {
    record Timber(Item sapling, Item log) {}
    static final Timber[] WOODS = {
        new Timber(Items.OAK_SAPLING, Items.OAK_LOG), new Timber(Items.SPRUCE_SAPLING, Items.SPRUCE_LOG),
        new Timber(Items.BIRCH_SAPLING, Items.BIRCH_LOG), new Timber(Items.JUNGLE_SAPLING, Items.JUNGLE_LOG),
        new Timber(Items.DARK_OAK_SAPLING, Items.DARK_OAK_LOG), new Timber(Items.ACACIA_SAPLING, Items.ACACIA_LOG),
        new Timber(Items.CHERRY_SAPLING, Items.CHERRY_LOG), new Timber(Items.MANGROVE_PROPAGULE, Items.MANGROVE_LOG)
    };
    enum Task {
        FARM(GREENHOUSE, Items.WHEAT_SEEDS, 6, "Cultivate two mandrake roots"),
        FORESTRY(ENCHANTED_GRANARY, Items.OAK_SAPLING, 4, "Grow six oak logs"),
        SORT(WITCHING_POST, Items.CARROT, 1, "Consolidate plain stacks in your backpack. Hotbar stays fixed"),
        BREW(GREENHOUSE, Items.NETHER_WART, 3, "Brew one Mutandis"),
        TEND(GRAND_ALTAR, Items.REDSTONE, 4, "Feed up to 120 power into a depleted altar"),
        EXCAVATE(SPIRIT_WELL, Items.COBBLED_DEEPSLATE, 32, "Sift for one koboldite dust below Y 0"),
        MASONRY(WITCHING_POST, Items.COBBLESTONE, 16, "Dress sixteen stone bricks"),
        REPAIR(SOUL_FORGE, Items.IRON_INGOT, 2, "Repair up to 32 durability on the tool held opposite your book"),
        ALLOY(SOUL_FORGE, Items.COPPER_INGOT, 8, "Master smith • smelt with 2 koboldite dust for one nugget");

        final EstateStation.Kind station;
        final Item material;
        final int count;
        final String action;
        Task(EstateStation.Kind station, Item material, int count, String action) {
            this.station = station; this.material = material; this.count = count; this.action = action;
        }
        boolean enabled(Chronicle b, Hobgoblin worker) {
            if (worker == null || !Homestead.linked(b, station)) return false;
            return switch (this) {
                case ALLOY -> worker.orders.experience(Commission.Trade.SMITH) >= 12
                        || worker.getPersistentData().getInt("WitcheryClanWork") >= 24;
                case EXCAVATE -> worker.getY() < 0;
                default -> true;
            };
        }
    }

    static int sort(Inventory inventory, boolean commit) {
        int moved = 0;
        for (int i = 9; i < inventory.items.size(); i++) {
            var target = inventory.items.get(i);
            if (!target.isStackable() || target.hasTag() || target.isEmpty()
                    || target.serializeNBT().contains("ForgeCaps")) continue;
            int room = target.getMaxStackSize() - target.getCount();
            for (int j = inventory.items.size() - 1; j > i && room > 0; j--) {
                var source = inventory.items.get(j);
                if (!ItemStack.isSameItemSameTags(target, source) || source.serializeNBT().contains("ForgeCaps")) continue;
                int n = Math.min(source.getCount(), room);
                if (!commit) return n;
                target.grow(n);
                source.shrink(n);
                moved += n;
                room -= n;
            }
        }
        if (moved > 0) inventory.setChanged();
        return moved;
    }

    static void page(Ledger l) {
        var b = l.b;
        var p = l.p;
        if (!Homestead.linked(b, WITCHING_POST)) {
            l.note("Foreman • nine trades", "Link a Witching Post and bring a leashed adult within eight blocks of it.");
            return;
        }
        var post = BlockPos.of(b.data.getLong(WITCHING_POST.id()));
        var workers = p.serverLevel().getEntitiesOfClass(Hobgoblin.class, new AABB(post).inflate(8),
                w -> w.isAlive() && !w.isBaby() && w.isLeashed() && !w.isWorshipping() && !w.isTrading()
                        && w.getMainHandItem().isEmpty() && w.orders.idle() && w.distanceToSqr(p) < 256
                        && post.closerToCenterThan(w.position(), 8) && p.level().mayInteract(p, w.blockPosition())
                        && (w.getLeashHolder() == p || w.getLeashHolder() instanceof net.minecraft.world.entity.decoration.LeashFenceKnotEntity));
        workers.sort(Comparator.comparingLong((Hobgoblin w) -> Math.max(b.clock(), w.getPersistentData().getLong("ClanRest")))
                .thenComparingDouble(w -> w.distanceToSqr(p)));
        var worker = workers.isEmpty() ? null : workers.get(0);
        long wait = worker == null ? 0 : Math.max(0, worker.getPersistentData().getLong("ClanRest") - b.clock());
        int experience = worker == null ? 0 : worker.getPersistentData().getInt("WitcheryClanWork");
        l.note("Foreman • " + workers.size() + " available • " + experience + "/24",
                worker == null ? "Leash an idle adult near the Post. Collect all orders first." :
                        "Nearest ready worker • " + (wait + 19) / 20 + "s rest • mastery after 24 jobs or 12 smith orders.");
        for (var task : Task.values()) {
            if (task == Task.FORESTRY) {
                for (var wood : WOODS) {
                    if (wood != WOODS[0] && l.count(wood.sapling) < 4) continue;
                    l.row("Forestry • 4 " + wood.sapling.getDescription().getString(),
                            task.station.title() + " • grow 6 " + wood.log.getDescription().getString(),
                            "clan_FORESTRY" + (worker == null ? "" : worker.getUUID()) + wood.sapling.getDescriptionId(),
                            wait == 0 && task.enabled(b, worker), () -> work(l, worker, task, post, wood));
                }
                continue;
            }
            String cost = task.count + " " + task.material.getDescription().getString();
            l.row(task + " • " + cost, task.station.title() + " • " + task.action,
                    "clan_" + task + (worker == null ? "" : worker.getUUID()),
                    wait == 0 && task.enabled(b, worker),
                    () -> work(l, worker, task, post, WOODS[0]));
        }
    }
    private static void work(Ledger l, Hobgoblin worker, Task task, BlockPos post, Timber wood) {
        var b = l.b;
        var p = l.p;
        var held = p.getMainHandItem().getItem() instanceof FieldGrimoire ? p.getOffhandItem() : p.getMainHandItem();
        var altar = task == Task.TEND ? AltarPower.nearest(p.serverLevel(), post) : null;
        if (task == Task.REPAIR && (!held.isDamageableItem() || !held.isDamaged())) {
            l.result = "Hold a damaged tool opposite the book"; return;
        }
        if (task == Task.SORT && sort(p.getInventory(), false) == 0) { l.result = "Already consolidated"; return; }
        if (task == Task.TEND && (altar == null || altar.capacity() <= altar.power())) {
            l.result = "Need a nearby altar below capacity"; return;
        }
        if (task == Task.ALLOY && l.count(KOBOLDITE_DUST.item()) < 2) { l.result = "Need two koboldite dust"; return; }
        if (!l.pay(task == Task.FORESTRY ? wood.sapling : task.material, task.count)) return;
        CompoundTag state = worker.getPersistentData();
        int next = Math.min(24, state.getInt("WitcheryClanWork") + 1);
        state.putInt("WitcheryClanWork", next);
        state.putLong("ClanRest", b.clock() + (next >= 24 ? 300 : 600));
        worker.setPersistenceRequired();
        worker.swing(InteractionHand.MAIN_HAND);
        switch (task) {
            case FARM -> l.give(MANDRAKE_ROOT.item(), 2);
            case FORESTRY -> l.give(wood.log, 6);
            case SORT -> l.result = "Moved " + sort(p.getInventory(), true) + " items";
            case BREW -> l.give(MUTANDIS.item(), 1);
            case TEND -> altar.refundPower(120);
            case EXCAVATE -> l.give(KOBOLDITE_DUST.item(), 1);
            case MASONRY -> l.give(Items.STONE_BRICKS, 16);
            case REPAIR -> held.setDamageValue(Math.max(0, held.getDamageValue() - 32));
            case ALLOY -> { l.pay(KOBOLDITE_DUST.item(), 2); l.give(KOBOLDITE_NUGGET.item(), 1); }
        }
        p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, worker.getX(), worker.getEyeY(), worker.getZ(), 8, .25, .25, .25, .05);
        Adventures.earn(b, Adventures.Court.CLANS, 1);
        if (LocalAffairs.active(b) && (task == Task.FORESTRY || task == Task.MASONRY)) {
            b.data.putBoolean("clanBox", true);
            l.result = "Clan crate prepared for Local affairs";
        }
        l.mark("job" + task);
    }
}
