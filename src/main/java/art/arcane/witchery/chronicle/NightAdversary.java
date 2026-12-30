package art.arcane.witchery.chronicle;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.UUID;

/** Short-lived, player-specific challengers. No ambient spawn placement, block edits or target swapping. */
public final class NightAdversary extends Monster {
    private static final EntityDataAccessor<Integer> FACTION =
            SynchedEntityData.defineId(NightAdversary.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BOSS =
            SynchedEntityData.defineId(NightAdversary.class, EntityDataSerializers.BOOLEAN);
    private final ServerBossEvent bar = new ServerBossEvent(Component.empty(),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
    private UUID challenger;
    private String slot = "";
    private long expires, day;
    private boolean enraged;

    public NightAdversary(EntityType<? extends NightAdversary> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.ATTACK_DAMAGE, 3)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FACTION, 0);
        entityData.define(BOSS, false);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.05, true));
    }

    public Faction faction() { return Faction.values()[entityData.get(FACTION)]; }
    public boolean boss() { return entityData.get(BOSS); }
    @Override public MobType getMobType() {
        return faction() == Faction.BLOOD ? MobType.UNDEAD : MobType.UNDEFINED;
    }

    private void describe(Faction faction, boolean boss) {
        entityData.set(FACTION, faction.ordinal());
        entityData.set(BOSS, boss);
        var name = Component.literal(boss ? faction.champion : faction.raider);
        setCustomName(name);
        bar.setName(name);
        bar.setColor(switch (faction) {
            case BLOOD -> BossEvent.BossBarColor.RED;
            case ASH -> BossEvent.BossBarColor.YELLOW;
            case VEIL -> BossEvent.BossBarColor.PURPLE;
        });
    }

    void challenge(Chronicle book, Faction faction, boolean boss) {
        describe(faction, boss);
        challenger = book.player.getUUID();
        slot = book.character.key();
        day = book.day();
        expires = level().getGameTime() + (boss ? 4800 : 2400);
        setPersistenceRequired();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(boss ? 75 + 15 * faction.ordinal() : 16 + 3 * faction.ordinal());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(boss ? 6 : 2);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(boss ? 0.5 : 0);
        setHealth(getMaxHealth());
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(faction.weapon()));
        setDropChance(EquipmentSlot.MAINHAND, 0);
        setTarget(book.player);
    }

    boolean belongsTo(Chronicle book) {
        return book != null && book.player.getUUID().equals(challenger) && book.character.key().equals(slot)
                && book.day() == day && level().getGameTime() < expires && distanceToSqr(book.player) <= 48 * 48;
    }

    @Override public boolean canAttack(LivingEntity victim) {
        return victim.getUUID().equals(challenger) && super.canAttack(victim);
    }

    @Override public void tick() {
        if (level() instanceof ServerLevel server && isAlive()) {
            if (tickCount % 20 == 0 || getTarget() == null) {
                var player = challenger == null ? null : server.getPlayerByUUID(challenger);
                var book = player instanceof ServerPlayer owner ? Chronicle.get(owner, false) : null;
                if (!belongsTo(book) || !Encounters.active(book)) {
                    discard();
                    return;
                }
                if (getTarget() != player) setTarget(player);
                if (boss() && !enraged && getHealth() <= getMaxHealth() / 2) {
                    enraged = true;
                    addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 4800, 0));
                    book.notifyPlayer(faction().champion + " accelerates • Beware stronger strikes");
                }
            }
            if (boss()) bar.setProgress(getHealth() / getMaxHealth());
        }
        super.tick();
    }

    @Override public boolean doHurtTarget(Entity victim) {
        if (!(victim instanceof Player player) || !canAttack(player) || !super.doHurtTarget(victim)) return false;
        int duration = enraged ? 90 : 50;
        switch (faction()) {
            case BLOOD -> heal(enraged ? 4 : 2);
            case ASH -> player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, 0));
            case VEIL -> player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, duration, enraged ? 1 : 0));
        }
        return true;
    }

    @Override protected void dropCustomDeathLoot(DamageSource source, int looting, boolean hitByPlayer) {
        super.dropCustomDeathLoot(source, looting, hitByPlayer);
        Entity killer = source.getEntity();
        if (killer instanceof TamableAnimal pet) killer = pet.getOwner();
        if (!(killer instanceof ServerPlayer owner)) return;
        var book = Chronicle.get(owner, false);
        if (belongsTo(book) && Encounters.active(book)) spawnAtLocation(trophy());
    }

    ItemStack trophy() {
        return new ItemStack(boss() ? faction().focus() : faction().sigil());
    }

    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (boss() && player.getUUID().equals(challenger)) bar.addPlayer(player);
    }

    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (challenger != null) tag.putUUID("Challenger", challenger);
        tag.putString("StudySlot", slot);
        tag.putString("Faction", faction().name());
        tag.putBoolean("Champion", boss());
        tag.putBoolean("Enraged", enraged);
        tag.putLong("Night", day);
        tag.putLong("Expires", expires);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        challenger = tag.hasUUID("Challenger") ? tag.getUUID("Challenger") : null;
        slot = tag.getString("StudySlot");
        day = tag.getLong("Night");
        expires = tag.getLong("Expires");
        enraged = tag.getBoolean("Enraged");
        for (var f : Faction.values()) if (f.name().equals(tag.getString("Faction"))) {
            describe(f, tag.getBoolean("Champion"));
            return;
        }
        expires = 0;
    }
}
