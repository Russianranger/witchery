package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.familiar.FamiliarBinding;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.integration.ExileHealth;
import art.arcane.witchery.registry.WitcheryEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static art.arcane.witchery.chronicle.ChronicleRules.Path.NECROMANCER;
import static art.arcane.witchery.chronicle.EstateStation.Kind.*;
import static art.arcane.witchery.chronicle.PathPerks.give;
import static net.minecraft.world.effect.MobEffects.*;

/** Existing familiar and undead entities remain the authoritative bodies. No death snapshot is ever cloned. */
@Mod.EventBusSubscriber(modid = Witchery.MODID)
public final class CompanionCare {
    private CompanionCare() {}
    enum Accessory {
        STONE(Items.AMETHYST_SHARD, "Protect your familiar while it is wounded"),
        CHARM(Items.GHAST_TEAR, "Cleanse a harmful effect from your familiar"),
        PACK(Items.LEATHER, "Bring nearby drops to your inventory using normal pickup rules"),
        INSIGNIA(Items.GOLD_INGOT, "Faster movement while pursuing a foe"),
        ADORNMENT(Items.GLOW_INK_SAC, "Trace your companion with a visible glow");
        final Item price;
        final String use;
        Accessory(Item price, String use) { this.price = price; this.use = use; }
    }

    static void familiar(Ledger l, TamableAnimal pet, String species) {
        var b = l.b;
        var d = b.data;
        String id = pet.getUUID().toString();
        String key = "accessory_" + species;
        l.note("Health " + (int) Math.ceil(pet.getHealth()) + " / " + (int) pet.getMaxHealth(),
                "Collar plus one accessory • " + (d.contains(key) ? d.getString(key) : "none") + " • skill recovery " + b.remaining("petWait") + "s");
        l.row("Invoke • " + species, "Give " + species + " a new order", "invoke" + id,
                b.trust(species) >= 4 && b.remaining("petWait") == 0, () -> invoke(l, pet, species));
        l.row("Return home", "Give " + species + " a new order", "dismiss" + id, !pet.isPassenger() && !pet.isVehicle()
                        && !pet.isLeashed() && pet.getTarget() == null, () -> {
                    FamiliarBinding.dismiss(l.p, pet);
                    l.result = "Dismissed safely • use the calling ritual to return";
                });
        for (var part : Accessory.values()) {
            l.row((part.name().equals(d.getString(key)) ? "★ " : "") + part.name(),
                    part.use + " • Trust 8, Spirit Well, 2 " + part.price.getDescription().getString() + " • replaces old accessory",
                    "pet_" + id + part, b.trust(species) >= 8 && !part.name().equals(d.getString(key))
                            && Homestead.linked(b, SPIRIT_WELL), () -> {
                        if (l.pay(part.price, 2)) d.putString(key, part.name());
                    });
        }
        String ward = "life_" + species;
        l.row("Soul anchor • " + (d.getBoolean(ward) ? "charged" : "empty"),
                "Trust 12 • Spirit Well • 1 Nether Star • prevent one fatal backlash. Use your rite to call the familiar again.",
                "anchor" + id, !d.getBoolean(ward) && b.trust(species) >= 12 && Homestead.linked(b, SPIRIT_WELL), () -> {
                    if (l.pay(Items.NETHER_STAR, 1)) d.putBoolean(ward, true);
                });
    }

    private static void invoke(Ledger l, TamableAnimal pet, String species) {
        var p = l.p;
        var foe = Retinue.foe(l.b);
        switch (species) {
            case "CAT" -> give(p, INVISIBILITY, 8);
            case "TOAD" -> { p.removeEffect(POISON); p.removeEffect(WEAKNESS); give(p, REGENERATION, 6); }
            case "OWL" -> { give(p, SLOW_FALLING, 18); give(p, NIGHT_VISION, 25); }
            case "RAVEN" -> { give(p, LUCK, 22); if (foe != null) give(foe, GLOWING, 22); }
            case "SNAKE" -> {
                if (foe == null) { l.result = "The snake needs a visible enemy"; return; }
                give(foe, POISON, 7); give(foe, MOVEMENT_SLOWDOWN, 6);
            }
            case "WOLF" -> { give(p, MOVEMENT_SPEED, 10); give(pet, DAMAGE_BOOST, 12); OracleBrew.restore(pet, 4); }
            case "IMP" -> { give(p, FIRE_RESISTANCE, 18); if (foe != null) foe.setSecondsOnFire(4); }
            default -> { return; }
        }
        l.b.data.putLong("petWait", l.b.clock() + (l.b.trust(species) >= 16 ? 900 : 1200));
        l.mark("invokePet");
    }

    static void accompany(Chronicle b, TamableAnimal pet, String species, String order) {
        var p = b.player;
        if (order.equals("Assist")) {
            var enemy = p.getLastHurtMob();
            if (enemy != null && p.tickCount - p.getLastHurtMobTimestamp() < 100 && PathPerks.hostile(p, enemy)
                    && p.distanceToSqr(enemy) <= 144 && pet.hasLineOfSight(enemy) && pet.canAttack(enemy)) pet.setTarget(enemy);
        }
        if (order.equals("Passive")) pet.setTarget(null);
        switch (b.data.getString("accessory_" + species)) {
            case "STONE" -> { if (pet.getHealth() < pet.getMaxHealth() / 2) give(pet, DAMAGE_RESISTANCE, 4); }
            case "CHARM" -> { pet.removeEffect(POISON); pet.removeEffect(WEAKNESS); }
            case "INSIGNIA" -> { if (pet.getTarget() != null) give(pet, MOVEMENT_SPEED, 5); }
            case "ADORNMENT" -> give(pet, GLOWING, 5);
            case "PACK" -> {
                if (order.equals("Stay") || pet.distanceToSqr(p) > 25) return;
                p.serverLevel().getEntitiesOfClass(ItemEntity.class, pet.getBoundingBox().inflate(1.5),
                        e -> e.isAlive() && !e.hasPickUpDelay() && pet.hasLineOfSight(e) && p.hasLineOfSight(e))
                        .stream().limit(3).forEach(e -> e.playerTouch(p));
            }
            default -> { }
        }
    }

    @SubscribeEvent
    public static void target(LivingChangeTargetEvent event) {
        if (event.getNewTarget() == null || !(event.getEntity() instanceof TamableAnimal pet)
                || !(pet instanceof art.arcane.witchery.familiar.Familiar familiar) || !familiar.isFamiliar()
                || !(pet.getOwner() instanceof ServerPlayer owner)) return;
        var b = Chronicle.get(owner, false);
        if (b != null && FamiliarBinding.nearby(owner) == pet && "Passive".equals(b.data.getString("order_" + b.species())))
            event.setCanceled(true);
    }

    public static boolean shelter(ServerPlayer owner) {
        var b = Chronicle.get(owner, false);
        if (b == null) return false;
        String key = "life_" + b.species();
        if (!b.data.getBoolean(key)) return false;
        b.data.remove(key);
        b.notifyPlayer("Soul anchor spent • call your familiar again with the rite");
        return true;
    }

    static void veteran(Ledger l, Mob mob) {
        var b = l.b;
        var tag = mob.getPersistentData();
        int kills = tag.getInt("HostKills");
        int plating = tag.getInt("HostPlate");
        l.note("Veteran • " + kills + "/24 • " + plating + " plate", "At 6 and 16 kills unlock armour and reconstruction. Store this troop in a reliquary to preserve its training.");
        boolean forge = Homestead.linked(b, SOUL_FORGE);
        l.row("Refit bone plate", "6 kills • 2 iron ingots • absorb up to 2 damage on each blow for 12 points total",
                "plate" + mob.getUUID(), forge && kills >= 6 && plating <= 0, () -> {
                    if (l.pay(Items.IRON_INGOT, 2)) tag.putInt("HostPlate", 12);
                });
        l.row(tag.getBoolean("HostKnot") ? "Reconstruction armed" : "Weave reconstruction",
                "16 kills • 2 diamonds • survive a lethal monster attack with 25% health. Mortal Coil still expires.",
                "rebuild" + mob.getUUID(), forge && kills >= 16 && !tag.getBoolean("HostKnot"), () -> {
                    if (l.pay(Items.DIAMOND, 2)) tag.putBoolean("HostKnot", true);
                });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void defend(LivingDamageEvent e) {
        if (!(e.getEntity() instanceof Mob unit) || e.getAmount() <= 0 || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !unit.hasEffect(WitcheryEffects.ENSLAVED.get()) || !(e.getSource().getEntity() instanceof Mob foe)) return;
        var owner = InfernalInfusion.ownerOf(unit);
        if (owner == null || !GraveHost.bound(owner, unit) || !PathPerks.hostile(owner, foe)) return;
        var b = PathPerks.active(owner, NECROMANCER);
        if (b == null || Retinue.role(unit, b) == null || Retinue.spent(b, Retinue.squad(b)) > Retinue.command(b)) return;
        var tag = unit.getPersistentData();
        int plate = Math.min(12, tag.getInt("HostPlate"));
        if (plate > 0) {
            float cost = Math.min(Math.min(plate, 2), e.getAmount());
            ExileHealth.settle(e, e.getAmount() - cost);
            tag.putInt("HostPlate", plate - (int) Math.ceil(cost));
        }
        if (e.getAmount() >= unit.getHealth() && tag.getBoolean("HostKnot")) {
            tag.remove("HostKnot");
            ExileHealth.settle(e, 0);
            unit.setHealth(Math.max(1, unit.getMaxHealth() / 4));
            b.notifyPlayer("Reconstructed " + unit.getName().getString());
        }
    }
}
