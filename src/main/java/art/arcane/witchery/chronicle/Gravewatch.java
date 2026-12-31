package art.arcane.witchery.chronicle;

import art.arcane.witchery.block.entity.AltarBlockEntity;
import art.arcane.witchery.integration.ExileCharacter;
import art.arcane.witchery.integration.ExileCombat;
import art.arcane.witchery.item.SpectralStoneItem;
import art.arcane.witchery.power.AltarPower;
import art.arcane.witchery.registry.WitcheryBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.Comparator;
import java.util.UUID;

/** One spirit arms one upgrade. Commit power in small installments so altar capacity never gates later ranks. */
public final class Gravewatch extends BlockEntity {
    static final int MAX = 5;
    private UUID keeper;
    private String slot = "";
    private int tier, paid;
    private boolean primed;
    private AltarBlockEntity source;

    public Gravewatch(BlockPos pos, BlockState state) { super(WitcheryBlockEntities.GRAVEWATCH.get(), pos, state); }
    int tier() { return tier; }
    static int cost(int next) { return 500 << (2 * (next - 1)); }
    int range() { return 5 + 2 * tier; }
    int shotCost() { return 4 + 2 * tier; }

    void assign(LivingEntity placer) {
        keeper = null;
        slot = "";
        if (placer instanceof ServerPlayer owner) {
            keeper = owner.getUUID();
            slot = ExileCharacter.current(owner).key();
        }
        source = null;
        setChanged();
    }

    private boolean matches(ServerPlayer owner, ExileCharacter character) {
        return character.ready() && owner.getUUID().equals(keeper) && slot.equals(character.key());
    }

    void inspect(Player player, ItemStack held) {
        if (!(player instanceof ServerPlayer owner)) return;
        if (keeper == null || slot.isEmpty() && owner.getUUID().equals(keeper)) assign(owner);
        if (!matches(owner, ExileCharacter.current(owner))) {
            owner.displayClientMessage(Component.literal("Gravewatch • Bound to another keeper or character"), true);
            return;
        }
        if (held.getItem() instanceof SpectralStoneItem) feed(owner, held);
        boolean paused = owner.level().hasNeighborSignal(worldPosition);
        String progress = tier == MAX ? "Fully awakened" : primed ? paid + " / " + cost(tier + 1) + " altar power"
                : "Needs one captured spirit and " + cost(tier + 1) + " power";
        String status = paused ? " • Paused by redstone" : AltarPower.nearest(owner.serverLevel(), worldPosition) == null
                ? " • No altar" : tier == 0 ? "" : " • Range " + range() + " • " + shotCost() + " per shot";
        owner.displayClientMessage(Component.literal("Gravewatch " + tier + "/5 • " + progress + status), true);
    }

    boolean feed(ServerPlayer owner, ItemStack held) {
        if (tier >= MAX || primed || !(held.getItem() instanceof SpectralStoneItem)) return false;
        int count = SpectralStoneItem.creatureCount(held);
        if (count == 0) return false;
        var stone = held.getCount() == 1 ? held : held.split(1);
        SpectralStoneItem.applyLegacyContents(stone, count == 1 ? 0 : (count - 1) << 4 | SpectralStoneItem.typeId(stone));
        if (held != stone) ItemHandlerHelper.giveItemToPlayer(owner, stone);
        primed = true;
        setChanged();
        return true;
    }

    int installment(int available) {
        return primed && tier < MAX ? Math.max(0, Math.min(available, Math.min(100, cost(tier + 1) - paid))) : 0;
    }

    void invest(int amount) {
        if (amount <= 0 || amount != installment(amount)) return;
        paid += amount;
        if (paid == cost(tier + 1)) {
            tier++;
            paid = 0;
            primed = false;
            if (level instanceof ServerLevel server) {
                server.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
                server.sendParticles(ParticleTypes.SOUL, worldPosition.getX() + 0.5, worldPosition.getY() + 1.3,
                        worldPosition.getZ() + 0.5, 18, 0.3, 0.3, 0.3, 0.04);
            }
        }
        setChanged();
    }

    static void tick(Level level, BlockPos pos, BlockState state, Gravewatch watch) {
        if (!(level instanceof ServerLevel server) || watch.keeper == null || (!watch.primed && watch.tier == 0)) return;
        long time = level.getGameTime() + (pos.asLong() ^ pos.asLong() >>> 32);
        if (time % 10 == 0 && server.getPlayerByUUID(watch.keeper) instanceof ServerPlayer player)
            watch.pulse(server, player, time);
    }

    void pulse(ServerLevel server, ServerPlayer player, long time) {
        if (server.hasNeighborSignal(worldPosition) || !player.isAlive() || player.isSpectator()
                || !worldPosition.closerToCenterThan(player.position(), 64)) return;
        var character = ExileCharacter.current(player);
        if (!matches(player, character)) return;
        if (source == null && time % 60 != 0) return;
        source = AltarPower.upkeepSource(server, worldPosition, source);
        if (source == null) return;
        if (tier > 0 && time % (tier <= 2 ? 40 : tier <= 4 ? 20 : 10) == 0)
            fire(server, player, character);
        if (time % 20 == 0 && primed) {
            int amount = installment((int) source.power());
            if (amount > 0 && source.consumePower(amount)) invest(amount);
        }
    }

    boolean target(ServerLevel level, ServerPlayer player, Mob mob) {
        if (mob instanceof NightAdversary || !PathPerks.hostile(player, mob) || !mob.isAttackable()
                || !player.canAttack(mob) || !worldPosition.closerToCenterThan(mob.position(), range())) return false;
        return level.clip(new ClipContext(muzzle(), mob.getEyePosition(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    private Vec3 muzzle() { return Vec3.atCenterOf(worldPosition).add(0, 0.55, 0); }

    private void fire(ServerLevel level, ServerPlayer owner, ExileCharacter character) {
        if (source.power() < shotCost()) return;
        var start = muzzle();
        var enemies = level.getEntitiesOfClass(Mob.class, new AABB(worldPosition).inflate(range()),
                mob -> target(level, owner, mob));
        enemies.sort(Comparator.comparingDouble(mob -> mob.distanceToSqr(start)));
        int shots = (tier + 1) / 2;
        for (var mob : enemies) {
            if (shots-- == 0 || !source.consumePower(shotCost())) break;
            Vec3 end = mob.getEyePosition();
            ExileCombat.strike(owner, mob, "Shadow", 3 + 2 * tier, character.inPack() ? character.level() : 1);
            for (int i = 0; i <= 10; i++) {
                var point = start.lerp(end, i * 0.1);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, point.x, point.y, point.z, 1, 0, 0, 0, 0);
            }
        }
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (keeper != null) tag.putUUID("Keeper", keeper);
        tag.putString("Slot", slot);
        tag.putInt("Tier", tier);
        tag.putInt("Paid", paid);
        tag.putBoolean("Primed", primed);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        keeper = tag.hasUUID("Keeper") ? tag.getUUID("Keeper") : null;
        slot = tag.getString("Slot");
        tier = Mth.clamp(tag.getInt("Tier"), 0, MAX);
        primed = tier < MAX && tag.getBoolean("Primed");
        paid = primed ? Mth.clamp(tag.getInt("Paid"), 0, cost(tier + 1) - 1) : 0;
        source = null;
    }
}
