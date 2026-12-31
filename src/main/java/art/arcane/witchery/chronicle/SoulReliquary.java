package art.arcane.witchery.chronicle;

import art.arcane.witchery.entity.CreatureAlignment;
import art.arcane.witchery.entity.SpectralUndead;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.integration.ExileCharacter;
import art.arcane.witchery.registry.WitcheryEffects;
import art.arcane.witchery.world.DreamTravel;
import art.arcane.witchery.world.WitcheryDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** An item is a single-use claim on an entity in the world's vault. Never load entity data from an item. */
public final class SoulReliquary extends Item {
    private static final String KEY = "WitcheryClaim";

    public SoulReliquary() { super(new Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE)); }

    @Override public boolean isFoil(ItemStack item) {
        return item.getTagElement(KEY) != null || super.isFoil(item);
    }

    @Override public void appendHoverText(ItemStack item, @Nullable Level level, List<Component> lines, TooltipFlag flags) {
        var claim = item.getTagElement(KEY);
        if (claim == null) lines.add(Component.literal("Necromancer • Sneak-use on your bound undead"));
        else {
            lines.add(Component.literal(claim.getString("Name") + " • " + claim.getString("Keeper")));
            lines.add(Component.literal("Use on solid ground to release. Mortal Coil still runs."));
        }
    }

    private static boolean allowed(ServerPlayer player) {
        return !player.isSpectator() && player.isAlive() && !DreamTravel.isSpiritWalking(player)
                && player.level().dimension() != WitcheryDimensions.DREAM;
    }

    private static boolean eligible(ServerPlayer player, Mob mob) {
        return mob.level() == player.level() && mob.isAlive() && mob.getMobType() == MobType.UNDEAD
                && !(mob instanceof NightAdversary) && !(mob instanceof TamableAnimal) && !CreatureAlignment.boss(mob)
                && !(mob instanceof SpectralUndead spirit && spirit.temporary()) && !mob.isLeashed()
                && !mob.isPassenger() && !mob.isVehicle() && mob.hasEffect(WitcheryEffects.ENSLAVED.get())
                && InfernalInfusion.owns(mob, player);
    }

    public static void capture(ServerPlayer player, ItemStack item, Mob mob) {
        if (!GraveHost.canRaise(player)) {
            tell(player, "Study Necromancy before sealing the dead.");
            return;
        }
        seal(player, item, mob, ExileCharacter.current(player));
    }

    static boolean seal(ServerPlayer player, ItemStack item, Mob mob, ExileCharacter character) {
        if (!allowed(player) || !character.ready() || item.getTagElement(KEY) != null || item.getCount() != 1
                || !eligible(player, mob) || mob.distanceToSqr(player) > 64) {
            tell(player, "Use an empty reliquary on your own unmounted, unleashed undead outside a dream.");
            return false;
        }
        var snapshot = new CompoundTag();
        if (!mob.save(snapshot)) return false;
        var vault = Vault.get(player);
        UUID key = UUID.randomUUID();
        var record = new CompoundTag();
        record.put("Entity", snapshot);
        record.putUUID("Owner", player.getUUID());
        record.putString("Slot", character.key());
        var coil = mob.getEffect(WitcheryEffects.MORTAL_COIL.get());
        if (coil != null && !coil.isInfiniteDuration())
            record.putLong("CoilEnd", player.server.overworld().getGameTime() + coil.getDuration());
        vault.records.put(key.toString(), record);
        vault.setDirty();
        var claim = item.getOrCreateTagElement(KEY);
        claim.putUUID("Key", key);
        claim.putString("Name", mob.getName().getString());
        claim.putString("Keeper", player.getGameProfile().getName());
        mob.discard();
        tell(player, "Sealed " + claim.getString("Name") + ". Use on solid ground to release.");
        return true;
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var item = context.getItemInHand();
        if (item.getTagElement(KEY) == null) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player) {
            BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
            if (!player.mayUseItemAt(pos, context.getClickedFace(), item)
                    || !release(player, item, pos, ExileCharacter.current(player))) return InteractionResult.FAIL;
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    static boolean release(ServerPlayer player, ItemStack item, BlockPos pos, ExileCharacter character) {
        var claim = item.getTagElement(KEY);
        if (claim == null || !claim.hasUUID("Key") || !allowed(player) || !character.ready()) return false;
        var vault = Vault.get(player);
        var key = claim.getUUID("Key").toString();
        var record = vault.records.getCompound(key);
        if (!record.hasUUID("Owner") || !record.getUUID("Owner").equals(player.getUUID())
                || !record.getString("Slot").equals(character.key())) {
            tell(player, "Only the original keeper and character can open a live seal.");
            return false;
        }
        // Resolve the original lifetime before placement checks. An expired spirit never needs spawn space.
        long remaining = record.getLong("CoilEnd") - player.server.overworld().getGameTime();
        if (record.contains("CoilEnd") && remaining <= 0) {
            vault.consume(key, item);
            tell(player, "The Mortal Coil ran out while sealed.");
            return true;
        }
        ServerLevel level = player.serverLevel();
        if (!level.hasChunkAt(pos) || !level.mayInteract(player, pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) return blocked(player);
        var data = record.getCompound("Entity").copy();
        if (!data.hasUUID("UUID")) return false;
        for (ServerLevel world : player.server.getAllLevels()) {
            if (world.getEntity(data.getUUID("UUID")) != null) return blocked(player);
        }
        // Load from a private copy. A rejected insertion must keep the saved creature intact.
        data.remove("Motion");
        if (!(EntityType.create(data, level).orElse(null) instanceof Mob mob) || !eligible(player, mob)) return false;
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), 0);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.fallDistance = 0;
        var box = mob.getBoundingBox();
        if (box.minY < level.getMinBuildHeight() || box.maxY > level.getMaxBuildHeight()
                || !level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                || !level.noCollision(mob, box) || level.containsAnyLiquid(box)
                || !level.getEntitiesOfClass(LivingEntity.class, box, Entity::isAlive).isEmpty()) return blocked(player);
        if (record.contains("CoilEnd")) {
            var effect = WitcheryEffects.MORTAL_COIL.get();
            var coil = mob.getEffect(effect);
            mob.removeEffectNoUpdate(effect);
            mob.addEffect(new MobEffectInstance(effect, (int) Math.min(Integer.MAX_VALUE, remaining),
                    coil == null ? 0 : coil.getAmplifier()));
        }
        InfernalInfusion.bind(mob, player);
        if (!level.addFreshEntity(mob)) return blocked(player);
        vault.consume(key, item);
        tell(player, "Released " + mob.getName().getString() + ".");
        return true;
    }

    private static boolean blocked(ServerPlayer player) {
        tell(player, "No safe space here. The seal remains intact.");
        return false;
    }

    private static void tell(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    static final class Vault extends SavedData {
        private final CompoundTag records = new CompoundTag();

        static Vault get(ServerPlayer player) {
            return player.server.overworld().getDataStorage().computeIfAbsent(Vault::load, Vault::new, "witchery_reliquaries");
        }

        static Vault load(CompoundTag tag) {
            var vault = new Vault();
            vault.records.merge(tag.getCompound("Claims"));
            return vault;
        }

        void consume(String key, ItemStack item) {
            records.remove(key);
            setDirty();
            item.removeTagKey(KEY);
        }

        @Override public CompoundTag save(CompoundTag tag) {
            tag.put("Claims", records.copy());
            return tag;
        }
    }
}
