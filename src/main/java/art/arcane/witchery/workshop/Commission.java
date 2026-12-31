package art.arcane.witchery.workshop;

import art.arcane.witchery.entity.Hobgoblin;
import art.arcane.witchery.item.WitcheryIngredient;
import art.arcane.witchery.registry.WitcheryItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.EnumMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** One paid queue per adult. Training belongs to the worker, materials to the customer. */
public final class Commission {
    public enum Trade {
        SMITH("smith_bundle", "goblin_rivet", () -> Items.IRON_NUGGET),
        FORESTER("forester_bundle", "amber_resin", () -> WitcheryIngredient.WOOD_ASH.item()),
        GLASSBLOWER("glass_bundle", "moon_glass", () -> WitcheryIngredient.GYPSUM.item()),
        WEAVER("weaver_bundle", "thorn_silk", () -> Items.STRING);

        public final String bundle;
        public final String product;
        private final Supplier<Item> extra;
        Trade(String bundle, String product, Supplier<Item> extra) {
            this.bundle = bundle;
            this.product = product;
            this.extra = extra;
        }
        public Item supply() { return WitcheryItems.WORKSHOP.get(bundle).get(); }
        public Item material() { return WitcheryItems.WORKSHOP.get(product).get(); }
        private static Trade from(ItemStack item) {
            if (item.getItem() instanceof WorkshopItem) {
                for (Trade trade : values()) if (item.is(trade.supply())) return trade;
            }
            return null;
        }
    }

    private static final int LIMIT = 4;
    private final EnumMap<Trade, Integer> practice = new EnumMap<>(Trade.class);
    private UUID customer;
    private Trade trade;
    private int pending, remaining, ready, produced;

    public boolean busy() { return pending > 0; }
    public boolean idle() { return trade == null && customer == null && pending == 0 && ready == 0; }
    public int experience(Trade role) { return practice.getOrDefault(role, 0); }
    private int duration() { return experience(trade) >= 12 ? 200 : experience(trade) >= 4 ? 300 : 400; }

    public InteractionResult interact(Hobgoblin worker, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || !worker.isAlive()
                || worker.isBaby() || player.isSpectator()) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        Trade offered = Trade.from(held);
        if (offered == null && !held.isEmpty() && !held.is(Items.SHEARS)) return InteractionResult.PASS;
        if (worker.level().isClientSide) return InteractionResult.SUCCESS;
        if (customer != null && !customer.equals(player.getUUID())) return tell(player, "reserved");
        if (held.is(Items.SHEARS)) {
            if (trade == null) return tell(player, "idle");
            release(player.getInventory()::placeItemBackInInventory);
            return tell(player, "cancel");
        }
        if (held.isEmpty()) {
            if (trade == null) return tell(player, "idle");
            if (ready > 0) {
                int amount = produced;
                var job = trade;
                deliver(player.getInventory()::placeItemBackInInventory);
                if (!busy()) clear();
                return tell(player, "collected", amount, job.material().getDescription(), experience(job));
            }
            return progress(player);
        }
        if (!worker.isLeashed() || worker.isTrading() || worker.isWorshipping() || !worker.getMainHandItem().isEmpty()
                || (worker.getLeashHolder() instanceof Player leader && leader != player)) return tell(player, "unavailable");
        if (trade != null && offered != trade) return tell(player, "occupied");
        if (pending + ready >= LIMIT) return tell(player, "full");
        if (held.hasTag()) return tell(player, "plain");
        if (!player.getAbilities().instabuild) held.shrink(1);
        trade = offered;
        customer = player.getUUID();
        if (pending++ == 0) remaining = duration();
        worker.setPersistenceRequired();
        return progress(player);
    }

    private InteractionResult progress(Player player) {
        return tell(player, "progress", trade.material().getDescription(), pending, (remaining + 19) / 20, experience(trade));
    }
    private static InteractionResult tell(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("workshop.witchery.order." + key, args), true);
        return InteractionResult.CONSUME;
    }

    public void tick(Hobgoblin worker) {
        if (!busy() || !(worker.level() instanceof ServerLevel level) || !worker.isLeashed() || worker.isBaby()
                || !worker.isAlive() || worker.isTrading() || worker.isWorshipping() || !worker.getMainHandItem().isEmpty()) return;
        if (--remaining > 0) {
            if (remaining % 40 == 0) {
                worker.swing(InteractionHand.MAIN_HAND);
                level.sendParticles(ParticleTypes.WAX_ON, worker.getX(), worker.getY(0.6), worker.getZ(), 4, 0.3, 0.2, 0.3, 0.02);
            }
            return;
        }
        produced += experience(trade) >= 12 ? 3 : 2;
        practice.put(trade, Math.min(12, experience(trade) + 1));
        ready++;
        if (--pending > 0) remaining = duration();
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, worker.getX(), worker.getY(1), worker.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        if (pending == 0 && level.getPlayerByUUID(customer) instanceof net.minecraft.server.level.ServerPlayer player && worker.distanceToSqr(player) < 1024)
            tell(player, "ready", produced, trade.material().getDescription());
    }

    private void deliver(Consumer<ItemStack> output) {
        if (ready == 0) return;
        ItemStack goods = new ItemStack(trade.material(), produced);
        ItemStack extra = new ItemStack(trade.extra.get(), ready);
        ready = produced = 0;
        output.accept(goods);
        output.accept(extra);
    }

    public int collect(Player player) {
        if (ready == 0 || !player.getUUID().equals(customer) || trade == null) return 0;
        int batches = ready;
        deliver(player.getInventory()::placeItemBackInInventory);
        if (!busy()) clear();
        return batches;
    }

    public void release(Consumer<ItemStack> output) {
        if (trade == null) return;
        deliver(output);
        if (pending > 0) output.accept(new ItemStack(trade.supply(), pending));
        clear();
    }

    private void clear() {
        trade = null;
        customer = null;
        ready = produced = pending = remaining = 0;
    }

    public void save(CompoundTag entity) {
        if (trade == null && practice.isEmpty()) return;
        var tag = new CompoundTag();
        practice.forEach((role, count) -> tag.putInt(role.bundle, count));
        if (trade != null) {
            tag.putUUID("Customer", customer);
            tag.putString("Trade", trade.bundle);
            tag.putInt("Pending", pending);
            tag.putInt("Ticks", remaining);
            tag.putInt("Ready", ready);
            tag.putInt("Produced", produced);
        }
        entity.put("WitcheryOrders", tag);
    }

    public void load(CompoundTag entity) {
        var tag = entity.getCompound("WitcheryOrders");
        clear();
        practice.clear();
        for (Trade role : Trade.values()) {
            if (tag.getInt(role.bundle) > 0) practice.put(role, Math.min(12, tag.getInt(role.bundle)));
            if (tag.getString("Trade").equals(role.bundle)) trade = role;
        }
        if (trade == null || !tag.hasUUID("Customer")) { clear(); return; }
        customer = tag.getUUID("Customer");
        ready = Mth.clamp(tag.getInt("Ready"), 0, LIMIT);
        produced = Mth.clamp(tag.getInt("Produced"), ready * 2, ready * 3);
        pending = Mth.clamp(tag.getInt("Pending"), 0, LIMIT - ready);
        remaining = pending == 0 ? 0 : Mth.clamp(tag.getInt("Ticks"), 1, duration());
        if (ready + pending == 0) clear();
    }
}
