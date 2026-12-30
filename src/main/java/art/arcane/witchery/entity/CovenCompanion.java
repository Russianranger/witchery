package art.arcane.witchery.entity;

import art.arcane.witchery.familiar.FamiliarBinding;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The charm summons a pet. Only the existing binding rite can make that pet a familiar. */
public abstract class CovenCompanion extends WitchPet {
    public static final class Raven extends CovenCompanion {
        public Raven(EntityType<Raven> type, Level level) { super(type, level); }
        @Override public FamiliarBinding.Type species() { return FamiliarBinding.Type.RAVEN; }
        @Override protected Item naturalDrop() { return Items.FEATHER; }
        @Override public boolean isFood(ItemStack food) { return food.is(Items.SWEET_BERRIES); }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.PARROT_AMBIENT; }
    }

    public static final class Snake extends CovenCompanion {
        public Snake(EntityType<Snake> type, Level level) { super(type, level); }
        @Override public FamiliarBinding.Type species() { return FamiliarBinding.Type.SNAKE; }
        @Override protected Item naturalDrop() { return Items.STRING; }
        @Override public boolean isFood(ItemStack food) { return food.is(Items.RABBIT); }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.CAT_HISS; }
    }

    public static final class Wolf extends CovenCompanion {
        public Wolf(EntityType<Wolf> type, Level level) { super(type, level); }
        @Override public FamiliarBinding.Type species() { return FamiliarBinding.Type.WOLF; }
        @Override protected Item naturalDrop() { return Items.BONE; }
        @Override public boolean isFood(ItemStack food) { return food.is(Items.BEEF); }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.WOLF_PANT; }
        @Override protected double naturalArmor() { return 2; }
    }

    public static final class Imp extends CovenCompanion {
        public Imp(EntityType<Imp> type, Level level) { super(type, level); }
        @Override public FamiliarBinding.Type species() { return FamiliarBinding.Type.IMP; }
        @Override protected Item naturalDrop() { return Items.CHARCOAL; }
        @Override public boolean isFood(ItemStack food) { return food.is(Items.BLAZE_POWDER); }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.ALLAY_AMBIENT_WITH_ITEM; }
    }

    private CovenCompanion(EntityType<? extends CovenCompanion> type, Level level) {
        super(type, level);
        if (flies()) moveControl = new FlyingMoveControl(this, 20, false);
    }

    public abstract FamiliarBinding.Type species();
    private boolean flies() { return this instanceof Raven || this instanceof Imp; }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 10).add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.FLYING_SPEED, 0.4).add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.ARMOR, 1);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this) {
            @Override public boolean canUse() { return isTame() && isOrderedToSit(); }
        });
        if (flies()) FlyingCompanionGoals.register(goalSelector, this);
        else {
            goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, false));
            goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.12, 6, 2, false));
            goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        }
        goalSelector.addGoal(11, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
    }

    @Override public boolean wantsToAttack(net.minecraft.world.entity.LivingEntity target,
                                            net.minecraft.world.entity.LivingEntity owner) {
        return target instanceof Enemy && !owner.isAlliedTo(target);
    }

    @Override protected PathNavigation createNavigation(Level level) {
        if (!flies()) return super.createNavigation(level);
        var navigation = new FlyingPathNavigation(this, level);
        navigation.setCanFloat(true);
        navigation.setCanPassDoors(true);
        return navigation;
    }

    @Override public void travel(Vec3 input) {
        if (flies() && !isNoGravity()) FlyingCompanionGoals.travel(this, input);
        else super.travel(input);
    }

    @Override protected String colorKey() { return "Collar"; }
    @Override protected void expire(ServerLevel server) {}
    @Override public boolean canMate(Animal other) { return false; }
    @Override @Nullable public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }
}
