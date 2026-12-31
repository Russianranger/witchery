package art.arcane.witchery.item;

import art.arcane.witchery.power.AltarPower;
import art.arcane.witchery.registry.WitcheryItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.WeakHashMap;

import art.arcane.witchery.entity.HornedHuntsman;
import art.arcane.witchery.entity.WitcheryBolt;
import art.arcane.witchery.registry.WitcherySounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

public final class BarkBeltItem extends WitchClothingItem.Dyeable {
    private static final String CHARGES = "WITCBarkPieces";

    private static final String GRADE = "WitcheryRootGrade";
    private static final int[] POWER = {500, 1200, 2400};
    private static final int[] SHARDS = {0, 1, 3};
    // Server-only continuity. No armor NBT churn while the wearer walks, no saved partial charge.
    private static final WeakHashMap<LivingEntity, Roots> ROOTS = new WeakHashMap<>();

    private static final class Roots {
        final ItemStack belt;
        final Vec3 origin;
        int lastTick;
        int ticks;

        Roots(ItemStack belt, LivingEntity wearer) {
            this.belt = belt;
            this.origin = wearer.position();
        }
    }

    public static int grade(ItemStack belt) {
        return belt.hasTag() ? Mth.clamp(belt.getTag().getInt(GRADE), 0, POWER.length) : 0;
    }

    private static String next(int grade) {
        return grade == POWER.length ? "Fully grafted" : "Next • Bark Graft + " + POWER[grade] + " altar power"
                + (SHARDS[grade] == 0 ? "" : " + " + SHARDS[grade] + " Prism Shard" + (SHARDS[grade] == 1 ? "" : "s"));
    }

    @Override public void appendHoverText(ItemStack item, @Nullable Level level, List<Component> lines, TooltipFlag flags) {
        super.appendHoverText(item, level, lines, flags);
        int grade = grade(item);
        lines.add(Component.literal("Bark " + storedCharges(item) + " • Grafts " + grade + "/3"));
        if (grade > 0) lines.add(Component.literal("+" + grade + " capacity • Root for " + (5 - grade) + "s per piece"));
        lines.add(Component.literal(next(grade)));
    }

    public static final class Graft extends Item {
        public Graft() { super(new Properties()); }

        @Override public void appendHoverText(ItemStack item, @Nullable Level level, List<Component> lines, TooltipFlag flags) {
            lines.add(Component.literal("Wear a Bark Belt and use near a powered altar."));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
            var held = user.getItemInHand(hand);
            if (user instanceof ServerPlayer player) {
                var belt = player.getItemBySlot(EquipmentSlot.LEGS);
                if (!(belt.getItem() instanceof BarkBeltItem)) {
                    player.displayClientMessage(Component.literal("Equip your Bark Belt first."), true);
                    return InteractionResultHolder.fail(held);
                }
                if (!graft(player, held, belt)) {
                    player.displayClientMessage(Component.literal(next(grade(belt))), true);
                    return InteractionResultHolder.fail(held);
                }
                player.displayClientMessage(Component.literal("Root grade " + grade(belt) + " • " + next(grade(belt))), true);
            }
            return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
        }

        private static boolean graft(ServerPlayer player, ItemStack held, ItemStack belt) {
            int current = grade(belt);
            if (current >= POWER.length || player.isSpectator()) return false;
            var shard = WitcheryItems.PRISM_SHARD.get();
            var inventory = player.getInventory();
            if (!player.isCreative() && inventory.countItem(shard) < SHARDS[current]) return false;
            var altar = AltarPower.nearest(player.serverLevel(), player.blockPosition());
            if (altar == null || !altar.consumePower(POWER[current])) return false;
            if (!player.isCreative()) {
                int owed = SHARDS[current];
                for (int slot = 0; owed > 0 && slot < inventory.getContainerSize(); slot++) {
                    ItemStack stack = inventory.getItem(slot);
                    if (!stack.is(shard)) continue;
                    int taken = Math.min(owed, stack.getCount());
                    stack.shrink(taken);
                    owed -= taken;
                }
                held.shrink(1);
            }
            ROOTS.remove(player);
            belt.getOrCreateTag().putInt(GRADE, current + 1);
            return true;
        }
    }

    public BarkBeltItem() {
        super(Style.BARK_BELT);
    }

    public static int visibleCharges(LivingEntity wearer) {
        ItemStack belt = wearer.getItemBySlot(EquipmentSlot.LEGS);
        if (!(belt.getItem() instanceof BarkBeltItem)) return 0;
        return Math.min(storedCharges(belt), capacity(wearer));
    }

    public static void recharge(LivingEntity wearer) {
        Level level = wearer.level();
        if (level.isClientSide) return;
        boolean natural = level.getGameTime() % 100 == 0;
        if (!natural && !(wearer instanceof Player)) return;
        ItemStack belt = wearer.getItemBySlot(EquipmentSlot.LEGS);
        if (!(belt.getItem() instanceof BarkBeltItem)) return;
        int grade = grade(belt);
        if (grade == 0 && !natural) return;
        int charges = storedCharges(belt);
        int capacity = capacity(wearer);
        if (charges >= capacity) return;
        int gain = 0;
        if (natural) {
            var surface = level.getBlockState(wearer.blockPosition().below());
            if (surface.is(Blocks.GRASS_BLOCK) || surface.is(Blocks.MYCELIUM)) gain++;
        }
        if (grade > 0 && wearer instanceof Player && wearer.onGround() && !wearer.isPassenger()
                && !wearer.isInWaterOrBubble() && !wearer.isSpectator()) {
            var roots = ROOTS.get(wearer);
            if (roots == null || roots.belt != belt || roots.lastTick + 1 != wearer.tickCount
                    || roots.origin.distanceToSqr(wearer.position()) > 0.0025) {
                roots = new Roots(belt, wearer);
                ROOTS.put(wearer, roots);
            }
            roots.lastTick = wearer.tickCount;
            if (++roots.ticks >= 20 * (5 - grade)) {
                roots.ticks = 0;
                gain++;
            }
        }
        if (gain == 0) return;
        belt.getOrCreateTag().putInt(CHARGES, Math.min(capacity, charges + gain));
        float pitch = (float) (0.8 + 2 * level.random.nextGaussian());
        level.playSound(null, wearer, WitcherySounds.WOOD_CREAK.get(), SoundSource.PLAYERS, 0.5F, pitch);
    }

    public static boolean absorb(LivingEntity wearer, DamageSource source) {
        if (source.getDirectEntity() == null && source.getEntity() == null || isWooden(source)) return false;
        int charges = visibleCharges(wearer);
        if (charges <= 0) return false;
        Level level = wearer.level();
        RandomSource random = level.getRandom();
        int spent = charges > 1 && random.nextDouble() < 0.25 ? 2 : 1;
        wearer.getItemBySlot(EquipmentSlot.LEGS).getOrCreateTag().putInt(CHARGES, charges - spent);
        for (int i = 0; i < spent; i++) {
            double x = wearer.getX() + (random.nextBoolean() ? 1 : -1);
            double z = wearer.getZ() + (random.nextBoolean() ? 1 : -1);
            var stick = new ItemEntity(level, x, wearer.getY() + 1.5, z, new ItemStack(Items.STICK));
            stick.setPickUpDelay(60);
            stick.lifespan = 60;
            level.addFreshEntity(stick);
        }
        return true;
    }

    private static boolean isWooden(DamageSource source) {
        if (source.getEntity() instanceof HornedHuntsman && !source.is(DamageTypeTags.IS_PROJECTILE)) return true;
        if (source.getEntity() instanceof LivingEntity attacker
                && attacker.getMainHandItem().getItem() instanceof SwordItem sword && sword.getTier() == Tiers.WOOD) return true;
        return source.getDirectEntity() instanceof WitcheryBolt bolt && bolt.isWoodenDamage();
    }

    private static int storedCharges(ItemStack belt) {
        return belt.hasTag() ? Math.max(0, belt.getTag().getInt(CHARGES)) : 0;
    }

    private static int capacity(LivingEntity wearer) {
        int charges = grade(wearer.getItemBySlot(EquipmentSlot.LEGS));
        for (ItemStack armor : wearer.getArmorSlots()) {
            if (armor.getItem() instanceof WitchClothingItem) charges += 2;
        }
        return charges;
    }
}
