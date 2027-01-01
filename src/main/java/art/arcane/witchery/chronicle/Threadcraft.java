package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.entity.WitcheryBolt;
import art.arcane.witchery.familiar.FamiliarBinding;
import art.arcane.witchery.integration.ExileCombat;
import art.arcane.witchery.integration.ExileHealth;
import art.arcane.witchery.item.WitcheryIngredient;
import art.arcane.witchery.lycanthropy.Lycanthropy;
import art.arcane.witchery.registry.WitcheryItems;
import art.arcane.witchery.vampirism.Vampirism;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;

import static net.minecraft.world.effect.MobEffects.*;

/** One personal charm alongside one offensive hex. Samples hold a registry key, never an entity or player UUID. */
@Mod.EventBusSubscriber(modid = Witchery.MODID)
public final class Threadcraft {
    private Threadcraft() {}
    enum Stitch {
        VENGEANCE(Items.FLINT, "Reflect up to 3 damage at the sampled species"),
        SOUL_LINK(Items.CHAIN, "Share up to 3 damage with healthy, nearby bound undead"),
        GUARDIAN(Items.FEATHER, "Shield a wounded familiar and heal it by 3"),
        SCAPEGOAT(Items.MILK_BUCKET, "Clear poison, weakness or blindness when struck"),
        HARVEST(Items.HONEYCOMB, "Mature witch herbs also yield bone meal"),
        HUNTER(Items.COMPASS, "Expose visible members of the sampled species on hit"),
        REBIRTH(Items.TOTEM_OF_UNDYING, "Survive one lethal monster blow in mortal form"),
        DOMINION(Items.LEAD, "Weaken an attacking member of the sampled species"),
        BLOOD_PACT(Items.REDSTONE_BLOCK, "Trade one health to heal a hurt bound undead by 4 on hit"),
        SPIRIT_VESSEL(Items.SOUL_LANTERN, "Every third strike on the sampled species gathers spectral dust");
        final Item cost;
        final String purpose;
        Stitch(Item cost, String purpose) { this.cost = cost; this.purpose = purpose; }
        boolean needsSample() { return this == HUNTER || this == DOMINION || this == VENGEANCE || this == SPIRIT_VESSEL; }
        int uses() { return this == REBIRTH ? 1 : 9; }
    }

    static void page(Ledger l) {
        var b = l.b;
        var d = b.data;
        var other = b.player.getMainHandItem().getItem() instanceof FieldGrimoire
                ? b.player.getOffhandItem() : b.player.getMainHandItem();
        if (other.getItem() instanceof art.arcane.witchery.item.TaglockItem && art.arcane.witchery.item.TaglockItem.isBound(other))
            l.note("Held taglock", String.valueOf(art.arcane.witchery.item.TaglockItem.boundName(other)));
        l.note("Prepared hex • " + (d.getInt("stitches") > 0 ? d.getString("hex") + " × " + d.getInt("stitches") : "none"),
                "A sewn charm and a prepared hex spend their own charges. Replace a hex under Poppets.");
        String sample = d.getString("kinTrace");
        int charges = d.getInt("threadUses");
        String type = charges == 0 ? "No charm" : d.getString("thread") + " × " + charges;
        l.note(type + " • " + d.getString("threadKind"), "Trace • " + (sample.isEmpty() ? "Arm a vial and strike a monster." : sample)
                + " One charm may accompany your offensive hex.");
        boolean armed = d.getBoolean("traceArmed");
        l.row(armed ? "Cancel sample" : "Arm a sample vial", "Spend a plain glass bottle on the next successful hostile hit. Replaces a stored trace.",
                "trace" + armed, armed || l.count(Items.GLASS_BOTTLE) > 0, () -> d.putBoolean("traceArmed", !armed));
        String signature = d.getString("thread") + charges;
        boolean cut = b.remaining("cutCharmUntil") > 0 && signature.equals(d.getString("cutCharm"));
        l.row(cut ? "Confirm unravel" : "Unravel charm", "Lose remaining uses. Confirm within ten seconds.",
                "undo" + signature + cut, charges > 0, () -> {
                    if (cut) { clear(b); d.remove("cutCharm"); d.remove("cutCharmUntil"); }
                    else { d.putString("cutCharm", signature); d.putLong("cutCharmUntil", b.clock() + 200); }
                });
        Item blank = WitcheryItems.getRequired("poppet").get();
        for (var stitch : Stitch.values()) {
            boolean hasTrace = !stitch.needsSample() || !sample.isEmpty();
            l.row("Sew " + stitch + " × " + stitch.uses(), stitch.purpose + ". Requires 1 rite, blank poppet, "
                    + stitch.cost.getDescription().getString() + (stitch.needsSample() ? " and trace." : "."),
                    "sew" + stitch + (stitch.needsSample() ? sample : ""), hasTrace && charges == 0 && b.count(ChronicleRules.Deed.RITE) > 0,
                    () -> {
                        if (l.count(blank) == 0) { l.result = "Need a plain blank poppet"; return; }
                        if (!l.pay(stitch.cost, 1) || !l.pay(blank, 1)) return;
                        if (stitch.cost == Items.MILK_BUCKET) l.give(Items.BUCKET, 1);
                        d.putString("thread", stitch.name());
                        d.putInt("threadUses", stitch.uses());
                        if (stitch.needsSample()) {
                            d.putString("threadKind", sample);
                            d.remove("kinTrace");
                        }
                        l.mark("sewn");
                    });
        }
    }

    private static void clear(Chronicle b) {
        b.data.remove("thread");
        b.data.remove("threadUses");
        b.data.remove("threadKind");
    }
    static Stitch active(Chronicle b) {
        if (b.data.getInt("threadUses") < 1 || b.remaining("threadWait") > 0) return null;
        for (var stitch : Stitch.values()) if (stitch.name().equals(b.data.getString("thread"))) return stitch;
        return null;
    }
    private static void use(Chronicle b) {
        int left = b.data.getInt("threadUses") - 1;
        if (left <= 0) {
            clear(b);
            b.notifyPlayer("The last stitch has parted");
        } else b.data.putInt("threadUses", left);
        b.data.putLong("threadWait", b.clock() + 60);
    }
    private static String species(LivingEntity mob) { return BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString(); }
    private static boolean matches(Chronicle b, Stitch stitch, LivingEntity mob) {
        return stitch != null && (!stitch.needsSample() || b.data.getString("threadKind").equals(species(mob)));
    }

    static void harvest(Chronicle b) {
        if (active(b) == Stitch.HARVEST) {
            use(b);
            ItemHandlerHelper.giveItemToPlayer(b.player, new ItemStack(Items.BONE_MEAL));
        }
    }
    private static void attack(Chronicle b, LivingEntity mob) {
        var p = b.player;
        if (!PathPerks.hostile(p, mob) || !p.canAttack(mob) || p.distanceToSqr(mob) > 32 * 32) return;
        if (b.data.getBoolean("traceArmed")) {
            for (var stack : p.getInventory().items) {
                if (!stack.is(Items.GLASS_BOTTLE) || stack.hasTag()) continue;
                stack.shrink(1);
                b.data.remove("traceArmed");
                b.data.putString("kinTrace", species(mob));
                b.notifyPlayer("Captured trace • " + species(mob));
                break;
            }
        }
        Stitch stitch = active(b);
        if (!matches(b, stitch, mob)) return;
        switch (stitch) {
            case HUNTER -> {
                p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(20),
                        m -> m.getType() == mob.getType() && PathPerks.hostile(p, m) && p.hasLineOfSight(m))
                        .stream().limit(8).forEach(m -> PathPerks.give(m, GLOWING, 20));
                use(b);
            }
            case BLOOD_PACT -> {
                if (p.getHealth() <= 4) return;
                for (var ally : Retinue.squad(b)) if (ally.getHealth() < ally.getMaxHealth()) {
                    use(b);
                    p.setHealth(p.getHealth() - 1);
                    OracleBrew.restore(ally, 4);
                    return;
                }
            }
            case SPIRIT_VESSEL -> {
                if (b.data.getInt("threadUses") % 3 == 1)
                    ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(WitcheryIngredient.SPECTRAL_DUST.item()));
                use(b);
            }
            default -> { }
        }
    }

    // Last priority lets the legacy shelf consume its own protection first.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damage(LivingDamageEvent e) {
        if (!(e.getAmount() > 0) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (e.getSource().getEntity() instanceof ServerPlayer player && e.getEntity() instanceof Mob) {
            var b = Chronicle.get(player, false);
            if (b != null && (b.data.getBoolean("traceArmed") || b.data.contains("thread"))) attack(b, e.getEntity());
            return;
        }
        if (!(e.getSource().getEntity() instanceof Mob mob) || !(e.getEntity() instanceof ServerPlayer p)
                || !PathPerks.hostile(p, mob) || !p.canAttack(mob) || WitcheryBolt.poweredAntiMagic(e.getSource())) return;
        var b = Chronicle.get(p, false);
        if (b == null) return;
        var stitch = active(b);
        if (!matches(b, stitch, mob)) return;
        switch (stitch) {
            case DOMINION -> { use(b); PathPerks.give(mob, WEAKNESS, 8); }
            case VENGEANCE -> {
                if (!p.hasLineOfSight(mob) || p.distanceToSqr(mob) > 256) return;
                use(b);
                ExileCombat.strike(ExileCombat.Channel.CHARM, p, mob, "Shadow", Math.min(3, e.getAmount() / 2),
                        b.character.inPack() ? b.character.level() : 1);
            }
            case GUARDIAN -> {
                var pet = FamiliarBinding.nearby(p);
                if (pet == null || pet.getHealth() >= pet.getMaxHealth()) return;
                use(b);
                OracleBrew.restore(pet, 3);
                PathPerks.give(pet, DAMAGE_RESISTANCE, 6);
            }
            case SOUL_LINK -> {
                float shared = Math.min(3, e.getAmount() * .25f);
                for (var ally : Retinue.squad(b)) if (ally.getHealth() > shared + 2) {
                    use(b);
                    ally.setHealth(ally.getHealth() - shared);
                    ExileHealth.settle(e, e.getAmount() - shared);
                    return;
                }
            }
            case SCAPEGOAT -> {
                if (p.removeEffect(POISON) || p.removeEffect(WEAKNESS) || p.removeEffect(BLINDNESS)) use(b);
            }
            case REBIRTH -> {
                if (e.getAmount() < p.getHealth() || Lycanthropy.isShifted(p) || Vampirism.isVampire(p)) return;
                use(b);
                ExileHealth.settle(e, 0);
                p.setHealth(Math.min(p.getMaxHealth(), 4));
                PathPerks.give(p, REGENERATION, 5);
            }
            default -> { }
        }
    }
}
