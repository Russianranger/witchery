package art.arcane.witchery.chronicle;

import art.arcane.witchery.chronicle.MirrorChart.Affix;
import art.arcane.witchery.entity.Reflection;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.integration.ExileBosses;
import art.arcane.witchery.integration.ExileEffects;
import art.arcane.witchery.registry.WitcheryEffects;
import art.arcane.witchery.registry.WitcheryItems;
import art.arcane.witchery.world.MirrorTravel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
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
    private BlockPos trialRoom;
    private int tier, affixes;
    int theme = -1;
    private int legend = -1;
    private Vec3 rupture;

    void legend(int number) {
        legend = number;
        affixes = switch (number) {
            case 0 -> Affix.HASTE.bit();
            case 1 -> Affix.LEECH.bit() | Affix.FROST.bit();
            case 2 -> Affix.RUPTURE.bit() | Affix.ARMOR.bit();
            default -> Affix.HASTE.bit() | Affix.RUPTURE.bit() | Affix.FROST.bit();
        };
        describe(faction(), true);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(180 + number * 110);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(7 + 2 * number);
        if (has(Affix.HASTE)) getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.325);
        if (has(Affix.ARMOR)) getAttribute(Attributes.ARMOR).setBaseValue(10);
        setHealth(getMaxHealth());
        if (level().getPlayerByUUID(challenger) instanceof ServerPlayer player)
            ExileBosses.match(this, player, Adventures.gate(number));
    }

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
        var name = Component.literal(tier == 0 ? boss ? faction.champion : faction.raider
                : "Mirror " + tier + " • " + faction.champion);
        if (legend >= 0) name = Component.literal(legend == 0 ? "Eclipse champion" : Adventures.LEGENDS[legend - 1]);
        for (var affix : Affix.values()) if (has(affix)) name.append(" • " + affix.title);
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

    void trial(Chronicle book, BlockPos room, int rank, int mask) {
        trialRoom = room.immutable();
        tier = rank;
        affixes = MirrorChart.valid(rank, mask);
        challenge(book, MirrorChart.faction(rank), true);
        expires = level().getGameTime() + 6000;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(90 + 30 * rank * rank);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(6 + 2 * rank);
        if (has(Affix.HASTE)) getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.325);
        if (has(Affix.ARMOR)) getAttribute(Attributes.ARMOR).setBaseValue(8);
        setHealth(getMaxHealth());
    }

    void alter(int mask) {
        affixes = mask & 31;
        getPersistentData().putBoolean("oathAdjusted",true);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(has(Affix.HASTE) ? .325 : .25);
        getAttribute(Attributes.ARMOR).setBaseValue(has(Affix.ARMOR) ? 8 : 0);
    }

    private boolean has(Affix affix) { return (affixes & affix.bit()) != 0; }

    boolean delayCache(Chronicle b, net.minecraft.world.phys.Vec3 hit) {
        if (theme != 3 || trialRoom == null || !active(b) || b.player != getTarget()) return false;
        return Beyond.delay(this, trialRoom, hit);
    }

    private boolean active(Chronicle book) {
        return belongsTo(book) && (tier == 0 ? Encounters.active(book) : MirrorChart.enabled(book.player));
    }

    boolean belongsTo(Chronicle book) {
        return book != null && book.player.getUUID().equals(challenger) && book.character.key().equals(slot)
                && level().getGameTime() < expires && book.player.level() == level()
                && (tier == 0 ? book.day() == day && distanceToSqr(book.player) <= 48 * 48
                : trialRoom != null && trialRoom.equals(MirrorTravel.clearedRoom(book.player))
                && Reflection.roomBounds(trialRoom).inflate(0.25).contains(position()));
    }

    @Override public boolean canAttack(LivingEntity victim) {
        return victim.getUUID().equals(challenger) && super.canAttack(victim);
    }

    @Override public void tick() {
        if (level() instanceof ServerLevel server && isAlive()) {
            if (tickCount % 20 == 0 || getTarget() == null) {
                var player = challenger == null ? null : server.getPlayerByUUID(challenger);
                var book = player instanceof ServerPlayer owner ? Chronicle.get(owner, false) : null;
                if (!active(book)) {
                    discard();
                    return;
                }
                if (getTarget() != player) setTarget(player);
                if (theme >= 0) Crossroads.sigil(this, server, book, trialRoom, theme);
                if (boss() && !enraged && getHealth() <= getMaxHealth() / 2) {
                    enraged = true;
                    addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 4800, 0));
                    book.notifyPlayer(faction().champion + " accelerates • Beware stronger strikes");
                }
            }
            if (theme >= 0 && tickCount % 20 == 10 && getTarget() instanceof ServerPlayer player) {
                var book = Chronicle.get(player, false);
                if (active(book)) Crossroads.sigil(this, server, book, trialRoom, theme);
            }
            if (theme >= 0 && getTarget() instanceof ServerPlayer player) Beyond.chamber(this, server, player, trialRoom, theme);
            if (has(Affix.RUPTURE) && getTarget() instanceof ServerPlayer player) fracture(server, player);
            if (boss()) bar.setProgress(getHealth() / getMaxHealth());
        }
        super.tick();
    }

    // Telegraph the same point for two seconds. Reload cancels the pending burst, never an invisible hit.
    private void fracture(ServerLevel server, ServerPlayer player) {
        int phase = tickCount % 140;
        if (phase == 60) rupture = player.position();
        if (rupture == null) return;
        if (phase == 100) {
            if (player.distanceToSqr(rupture) <= 4 && hasLineOfSight(player))
                player.hurt(damageSources().indirectMagic(this, this), 3 + 2 * tier);
            server.sendParticles(ParticleTypes.REVERSE_PORTAL, rupture.x, rupture.y + 0.3, rupture.z,
                    42, 0.85, 0.5, 0.85, 0.1);
            rupture = null;
        } else if (phase % 5 == 0) {
            for (int i = 0; i < 16; i++) {
                double angle = i * Math.PI / 8;
                server.sendParticles(ParticleTypes.WITCH, rupture.x + 2 * Math.cos(angle), rupture.y + 0.1,
                        rupture.z + 2 * Math.sin(angle), 1, 0, 0, 0, 0);
            }
        }
    }

    @Override public boolean doHurtTarget(Entity victim) {
        if (!(victim instanceof Player player) || !canAttack(player) || !super.doHurtTarget(victim)) return false;
        if (has(Affix.LEECH)) OracleBrew.restore(this, 5);
        if (has(Affix.FROST)) player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
        int duration = enraged ? 90 : 50;
        switch (faction()) {
            case BLOOD -> OracleBrew.restore(this, enraged ? 4 : 2);
            case ASH -> player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, 0));
            case VEIL -> ExileEffects.add(player, new MobEffectInstance(MobEffects.WEAKNESS, duration, enraged ? 1 : 0));
        }
        return true;
    }

    @Override protected void dropCustomDeathLoot(DamageSource source, int looting, boolean hitByPlayer) {
        super.dropCustomDeathLoot(source, looting, hitByPlayer);
        Entity killer = source.getEntity();
        if (killer instanceof TamableAnimal pet) killer = pet.getOwner();
        if (tier > 0 && killer instanceof Mob mob && mob.getMobType() == MobType.UNDEAD
                && mob.hasEffect(WitcheryEffects.ENSLAVED.get())) killer = InfernalInfusion.ownerOf(mob);
        if (!(killer instanceof ServerPlayer owner)) return;
        var book = Chronicle.get(owner, false);
        if (!active(book)) return;
        if (tier > 0 && theme >= 0) Beyond.treasure(book, this);
        Adventures.cleared(book, tier, theme, legend);
        spawnAtLocation(trophy());
        if (tier > 0) {
            if (theme >= 0 && getPersistentData().getBoolean("SigilBroken")) spawnAtLocation(WitcheryItems.PRISM_SHARD.get());
            spawnAtLocation(new ItemStack(WitcheryItems.PRISM_SHARD.get(), MirrorChart.shards(tier)));
            spawnAtLocation(new ItemStack(faction().sigil(), tier));
            if (tier == 3) spawnAtLocation(WitcheryItems.GLASS_HEART.get());
            book.notifyPlayer("Mirror trial cleared • " + MirrorChart.shards(tier) + " Prism Shards");
        }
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
        if (legend >= 0) {
            tag.putInt("Legend", legend);
            tag.putInt("Affixes", affixes);
        }
        if (theme >= 0) tag.putInt("Theme", theme);
        if (trialRoom != null) {
            tag.putLong("TrialRoom", trialRoom.asLong());
            tag.putInt("TrialTier", tier);
            tag.putInt("Affixes", affixes);
        }
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        challenger = tag.hasUUID("Challenger") ? tag.getUUID("Challenger") : null;
        slot = tag.getString("StudySlot");
        day = tag.getLong("Night");
        expires = tag.getLong("Expires");
        if (tag.contains("Legend") && tag.getInt("Legend") >= 0 && tag.getInt("Legend") <= Adventures.LEGENDS.length) {
            legend = tag.getInt("Legend");
            affixes = tag.getInt("Affixes");
        }
        theme = tag.contains("Theme") ? tag.getInt("Theme") : -1;
        enraged = tag.getBoolean("Enraged");
        if (tag.contains("TrialRoom")) {
            trialRoom = BlockPos.of(tag.getLong("TrialRoom"));
            tier = tag.getInt("TrialTier");
            if (tier < 1 || tier > 3) {
                expires = 0;
                return;
            }
            affixes = getPersistentData().getBoolean("oathAdjusted") ? tag.getInt("Affixes") & 31 : MirrorChart.valid(tier, tag.getInt("Affixes"));
        }
        for (var f : Faction.values()) if (f.name().equals(tag.getString("Faction"))) {
            describe(f, tag.getBoolean("Champion"));
            return;
        }
        expires = 0;
    }
}
