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
    private Ward ward = Ward.GRAVEWATCH;
    private AltarBlockEntity source;

    public Gravewatch(BlockPos pos, BlockState state) { super(WitcheryBlockEntities.GRAVEWATCH.get(), pos, state); }
    int tier() { return tier; }
    static int cost(int next) { return FieldRules.watchCost(next); }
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
        if (owner.isShiftKeyDown() && !held.hasTag()) {
            for (var head : Ward.values()) if (held.is(head.catalyst) && head != ward) {
                ward = head;
                updateHead();
                if (!owner.isCreative()) held.shrink(1);
                setChanged();
                var book = Chronicle.get(owner, false);
                if (book != null) FieldNotes.mark(book, "ward");
                break;
            }
        }
        if (held.getItem() instanceof SpectralStoneItem) feed(owner, held);
        boolean paused = owner.level().hasNeighborSignal(worldPosition);
        String progress = tier == MAX ? "Fully awakened" : primed ? paid + " / " + cost(tier + 1) + " altar power"
                : "Needs one captured spirit and " + cost(tier + 1) + " power";
        String status = paused ? " • Paused by redstone" : AltarPower.nearest(owner.serverLevel(), worldPosition) == null
                ? " • No altar" : tier == 0 ? "" : " • Range " + range() + " • " + shotCost() + " per shot";
        owner.displayClientMessage(Component.literal(ward.title + " " + tier + "/5 • " + progress + status), true);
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

    private void updateHead() {
        var state = getBlockState();
        if (level instanceof ServerLevel && state.hasProperty(GravewatchBlock.HEAD)
                && state.getValue(GravewatchBlock.HEAD) != ward.ordinal())
            level.setBlock(worldPosition, state.setValue(GravewatchBlock.HEAD, ward.ordinal()), 2);
    }

    // The block entity remains authoritative, including legacy saves and NBT placement.
    static void tick(Level level, BlockPos pos, BlockState state, Gravewatch watch) {
        if (state.getValue(GravewatchBlock.HEAD) != watch.ward.ordinal()) watch.updateHead();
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
        if (ward == Ward.MONOLITH && tier > 0 && time % 40 == 0 && source.consumePower(shotCost()))
            WardField.power(server, worldPosition, range());
        if (tier > 0 && time % (tier <= 2 ? 40 : tier <= 4 ? 20 : 10) == 0)
            fire(server, player, character);
        if (time % 20 == 0 && primed) {
            var book = Chronicle.get(player, false);
            int reserve = book != null && book.data.getBoolean("reserve") ? 500 : 0;
            int amount = installment(Math.max(0, (int) source.power() - reserve));
            if (amount > 0 && source.consumePower(amount)) invest(amount);
        }
    }

    boolean target(ServerLevel level, ServerPlayer player, Mob mob) {
        if (Frost.protectedFrom(player, mob) || mob instanceof NightAdversary || !PathPerks.hostile(player, mob) || !mob.isAttackable()
                || !player.canAttack(mob) || !worldPosition.closerToCenterThan(mob.position(), range())) return false;
        return level.clip(new ClipContext(muzzle(), mob.getEyePosition(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    // A bell can call on the keeper's ward. All ordinary targeting and funding
    // checks still apply, including loaded range, walls and a redstone shutdown.
    boolean bell(ServerPlayer p,Mob raider) {
        if (tier<1 || isRemoved() || level!=p.level() || !p.isAlive() || p.isSpectator()
                || !worldPosition.closerToCenterThan(p.position(),32) || level.hasNeighborSignal(worldPosition)) return false;
        var profile=ExileCharacter.current(p);
        if (!matches(p,profile)) return false;
        if (raider==null) return true;
        if (!target(p.serverLevel(),p,raider)) return false;
        source=AltarPower.upkeepSource(p.serverLevel(),worldPosition,source);
        if (source==null || !source.consumePower(shotCost())) return false;
        ExileCombat.strike(ExileCombat.Channel.WARD,p,raider,"Shadow",3+2*tier,profile.inPack()?profile.level():1);
        ward.trigger(p,raider,tier);
        return true;
    }

    boolean awake(ServerLevel level) {
        return tier > 0 && ward == Ward.MONOLITH && !isRemoved() && keeper != null
                && !level.hasNeighborSignal(worldPosition)
                && level.getPlayerByUUID(keeper) instanceof ServerPlayer owner && owner.isAlive() && !owner.isSpectator()
                && worldPosition.closerToCenterThan(owner.position(), 64) && matches(owner, ExileCharacter.current(owner));
    }

    @Override public void setRemoved() {
        if (level instanceof ServerLevel server) WardField.remove(server, worldPosition);
        super.setRemoved();
    }

    private Vec3 muzzle() { return Vec3.atCenterOf(worldPosition).add(0, 0.55, 0); }

    private void fire(ServerLevel level, ServerPlayer owner, ExileCharacter character) {
        if (source.power() < shotCost()) return;
        var start = muzzle();
        if (ward == Ward.OBELISK) {
            for (var arrow : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.AbstractArrow.class,
                    new AABB(worldPosition).inflate(range()))) {
                if (arrow instanceof net.minecraft.world.entity.projectile.ThrownTrident
                        || !(arrow.getOwner() instanceof Mob mob) || !PathPerks.hostile(owner, mob)
                        || arrow.getDeltaMovement().dot(start.subtract(arrow.position())) <= 0
                        || !worldPosition.closerToCenterThan(arrow.position(), range())
                        || level.clip(new ClipContext(start, arrow.position(), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, owner)).getType() != HitResult.Type.MISS) continue;
                if (!source.consumePower(shotCost())) return;
                var velocity = arrow.getDeltaMovement();
                arrow.setDeltaMovement(-velocity.x, Math.max(0.2, velocity.y), -velocity.z);
                arrow.hasImpulse = true;
                level.sendParticles(ParticleTypes.END_ROD, arrow.getX(), arrow.getY(), arrow.getZ(), 6, .2, .2, .2, .05);
                return;
            }
        }
        if (ward == Ward.BEACON || ward == Ward.TOTEM) {
            for (var ally : level.getEntitiesOfClass(Mob.class, new AABB(worldPosition).inflate(range()))) {
                if (!worldPosition.closerToCenterThan(ally.position(), range()) || !owner.hasLineOfSight(ally)) continue;
                boolean undead = GraveHost.bound(owner, ally);
                if (ward == Ward.BEACON && undead && ally.getHealth() < ally.getMaxHealth()) {
                    if (source.consumePower(shotCost())) OracleBrew.restore(ally, 1 + tier);
                    return;
                }
                if (ward == Ward.TOTEM && !ally.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED)
                        && (undead || ally instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isOwnedBy(owner))) {
                    if (source.consumePower(shotCost())) PathPerks.give(ally, net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 3 + tier);
                    return;
                }
            }
        }
        var enemies = level.getEntitiesOfClass(Mob.class, new AABB(worldPosition).inflate(range()),
                mob -> target(level, owner, mob));
        enemies.sort(Comparator.comparingDouble(mob -> mob.distanceToSqr(start)));
        int shots = (tier + 1) / 2;
        for (var mob : enemies) {
            if (shots-- == 0 || !source.consumePower(shotCost())) break;
            Vec3 end = mob.getEyePosition();
            ExileCombat.strike(ExileCombat.Channel.WARD, owner, mob, "Shadow", (ward == Ward.GRAVEWATCH ? 3 : 1) + 2 * tier,
                    character.inPack() ? character.level() : 1);
            ward.trigger(owner, mob, tier);
            if (ward == Ward.BRAZIER) enemies.stream().filter(other -> other != mob && mob.distanceToSqr(other) < 9)
                    .limit(tier).forEach(other -> other.setSecondsOnFire(2));
            if (ward == Ward.LANTERN) enemies.stream().limit(2 + tier)
                    .forEach(other -> PathPerks.give(other, net.minecraft.world.effect.MobEffects.GLOWING, 5 + tier));
            for (int i = 0; i <= 10; i++) {
                var point = start.lerp(end, i * 0.1);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, point.x, point.y, point.z, 1, 0, 0, 0, 0);
            }
        }
    }

    static void dashboard(Ledger l) {
        var p = l.p;
        var level = p.serverLevel();
        var core = AltarPower.nearest(level, p.blockPosition());
        l.note("Nearest altar • " + (core == null ? "none" : (int)core.power() + " / " + core.capacity()),
                "Loaded wards within 32 blocks • sneak-use a catalyst to switch heads.");
        int n = 0;
        for (int x = p.chunkPosition().x - 2; x <= p.chunkPosition().x + 2; x++)
            for (int z = p.chunkPosition().z - 2; z <= p.chunkPosition().z + 2; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var tile : chunk.getBlockEntities().values()) {
                    if (!(tile instanceof Gravewatch w) || !w.matches(p, l.b.character)
                            || !w.worldPosition.closerToCenterThan(p.position(), 32) || w.isRemoved()) continue;
                    var pos = w.worldPosition;
                    var status = level.hasNeighborSignal(pos) ? "Paused" : w.primed ? w.paid + " / " + cost(w.tier + 1)
                            : w.tier == MAX ? "Max" : "Next " + cost(w.tier + 1);
                    l.note(w.ward.title + " " + w.tier + "/5 • " + pos.toShortString(),
                            status + " • range " + w.range() + " • " + w.shotCost() + " per use");
                    if (++n >= 32) return;
                }
            }
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (keeper != null) tag.putUUID("Keeper", keeper);
        tag.putString("Slot", slot);
        tag.putString("Ward", ward.name());
        tag.putInt("Tier", tier);
        tag.putInt("Paid", paid);
        tag.putBoolean("Primed", primed);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        keeper = tag.hasUUID("Keeper") ? tag.getUUID("Keeper") : null;
        slot = tag.getString("Slot");
        ward = Ward.load(tag.getString("Ward"));
        tier = Mth.clamp(tag.getInt("Tier"), 0, MAX);
        primed = tier < MAX && tag.getBoolean("Primed");
        paid = primed ? Mth.clamp(tag.getInt("Paid"), 0, cost(tier + 1) - 1) : 0;
        source = null;
    }
}
