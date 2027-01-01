package art.arcane.witchery.chronicle;

import art.arcane.witchery.integration.ExileEffects;
import art.arcane.witchery.power.AltarPower;
import art.arcane.witchery.registry.WitcheryItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.List;

import static art.arcane.witchery.chronicle.ChronicleRules.Deed.*;
import static art.arcane.witchery.chronicle.EstateStation.Kind.*;
import static art.arcane.witchery.chronicle.Homestead.linked;
import static art.arcane.witchery.item.WitcheryIngredient.*;
import static net.minecraft.world.effect.MobEffects.*;

/** Supplements a successful cast. Never replays a rite or duplicates an offering. */
public final class Witchcraft {
    enum Seal {
        AMPLIFICATION("Strength after a rite"), EXPANSION("Illuminate foes within 16 blocks"),
        PERSISTENCE("A minute of resistance"), CONSERVATION("Return 20% of offered power, up to 100"),
        CONCEALMENT("Fade from view"), SACRIFICE("Trade 2 health for absorption"),
        BINDING("Heal your bound undead"), ECHO("Recover one gypsum");
        final String detail;
        Seal(String detail) { this.detail = detail; }
    }
    enum Hex {
        MANACLES("Slow"), FRAILTY("Weaken"), VENOM("Poison"), BEACON("Expose"),
        CINDERS("Ignite"), RIME("Freeze"), SAPPING("Heal the attacker"), DISPEL("Strip strength"),
        SILENCE("Break pursuit"), BANISH("Knock back");
        final String title;
        Hex(String title) { this.title = title; }
    }
    enum Infusion {
        ROOTWALK("Rootwalk", MOVEMENT_SPEED, DIG_SPEED),
        MOTH("Night moth", NIGHT_VISION, SLOW_FALLING),
        STONE("Heart of stone", DAMAGE_RESISTANCE, MOVEMENT_SLOWDOWN),
        BOG("Bogwalker", WATER_BREATHING, DOLPHINS_GRACE),
        HUNTER("Wild hunt", DAMAGE_BOOST, HUNGER);
        final String name;
        final MobEffect first, second;
        Infusion(String name, MobEffect first, MobEffect second) {
            this.name = name; this.first = first; this.second = second;
        }
    }

    static void page(Ledger l) {
        var b = l.b;
        var d = b.data;
        if (l.section == Ledger.Section.HEXES) {
            Threadcraft.page(l);
            l.note("Prepared • " + d.getString("hex"), d.getInt("stitches") + " hits left • hostile creatures only");
            if (d.getInt("stitches") > 0) {
                String signature = d.getString("hex") + d.getInt("stitches");
                boolean armed = signature.equals(d.getString("cutHex")) && b.remaining("cutUntil") > 0;
                l.row(armed ? "Confirm • cut remaining stitches" : "Discard this hex",
                        "Lose " + d.getInt("stitches") + " hits. Click twice within ten seconds. Your sewn charm stays.",
                        (armed ? "confirmCut" : "armCut") + signature, true, () -> {
                            if (!armed) {
                                d.putString("cutHex", signature);
                                d.putLong("cutUntil", b.clock() + 200);
                            } else {
                                d.remove("hex"); d.remove("stitches"); d.remove("cutHex"); d.remove("cutUntil");
                            }
                        });
            }
            for (var hex : Hex.values()) l.row(hex + " • " + hex.title, "Use the remaining stitches first. One blank poppet prepares 12 hits.",
                    "hex" + hex, b.count(RITE) >= 1 && d.getInt("stitches") == 0, () -> {
                        if (!l.pay(WitcheryItems.getRequired("poppet").get(), 1)) return;
                        d.putString("hex", hex.name());
                        d.putInt("stitches", 12);
                        l.mark("poppet");
                    });
            return;
        }
        if (l.section == Ledger.Section.GARDEN) {
            Item[] plants = {MANDRAKE_ROOT.item(), BELLADONNA_FLOWER.item(), WORMWOOD.item(),
                    ENDER_DEW.item(), GRAVEYARD_DUST.item()};
            boolean garden = linked(b, GREENHOUSE);
            for (var drink : Infusion.values()) {
                Item plant = plants[drink.ordinal()];
                int amount = b.count(HERB) >= 25 || Retinue.has(b, "Alchemist") ? 1 : 2;
                l.row("Bottle • " + drink.name, "Greenhouse • glass bottle + " + amount + " " + plant.getDescription().getString()
                        + " • " + drink.first.getDisplayName().getString() + " + " + drink.second.getDisplayName().getString(),
                        "brew" + drink, garden && l.count(Items.GLASS_BOTTLE) > 0, () -> {
                            if (!l.pay(plant, amount) || !l.pay(Items.GLASS_BOTTLE, 1)) return;
                            var potion = new ItemStack(Items.POTION).setHoverName(Component.literal(drink.name));
                            PotionUtils.setCustomEffects(potion, List.of(new MobEffectInstance(drink.first, 900),
                                    new MobEffectInstance(drink.second, 600)));
                            ItemHandlerHelper.giveItemToPlayer(l.p, potion);
                            l.mark("brew" + drink);
                        });
            }
            int bed = d.getInt("seedbed");
            boolean ready = b.remaining("sprout") == 0;
            for (int i = 0; i < 3; i++) {
                int seed = i + 1;
                Item plant = plants[i];
                l.row((bed == seed ? "Harvest " : "Plant ") + plant.getDescription().getString(),
                        bed == 0 ? "Greenhouse • plant one sample for three • 3 min" : "Crop ready in " + b.remaining("sprout") + "s",
                        "garden" + seed + "-" + bed, garden && (bed == 0 || bed == seed && ready), () -> {
                            if (bed == 0) {
                                if (!l.pay(plant, 1)) return;
                                d.putInt("seedbed", seed);
                                d.putLong("sprout", b.clock() + (Retinue.has(b, "Gardener") ? 1800 : 3600));
                            } else {
                                d.remove("seedbed");
                                l.give(plant, "Nature".equals(d.getString("doctrine")) ? 6 : 3);
                                l.mark("harvest");
                            }
                        });
            }
            return;
        }
        int phase = Math.floorMod(b.day(), 8);
        boolean sky = linked(b, OBSERVATORY) && ChronicleRules.isNight(b.time());
        l.note("Lunar phase " + phase + " • " + Seal.values()[phase], "At night the Observatory waives the matching rite requirement.");
        for (var seal : Seal.values()) {
            boolean learned = d.getBoolean("known" + seal);
            int need = seal.ordinal() + 1;
            boolean available = learned || linked(b, ARCANE_LIBRARY) && (b.count(RITE) >= need || sky && seal.ordinal() == phase);
            boolean prepared = seal.name().equals(d.getString("prepared"));
            l.row((prepared ? "★ " : learned ? "Prepare " : "Study ") + seal,
                    seal.detail + (learned ? " • 1 redstone per cast" : " • Library, 1 book and " + need + " rites"),
                    (learned ? "cast" : "study") + seal, available && !prepared && (!learned || d.getString("prepared").isEmpty()), () -> {
                        if (!l.pay(learned ? Items.REDSTONE : Items.BOOK, 1)) return;
                        if (learned) d.putString("prepared", seal.name());
                        else {
                            d.putBoolean("known" + seal, true);
                            l.mark("study" + seal);
                        }
                    });
        }
        RitualStudy.page(l);
    }

    public static void completed(ServerPlayer p, BlockPos pos, int offered) {
        var b = Chronicle.get(p, false);
        if (b == null || !pos.closerToCenterThan(p.position(), 32)) return;
        RitualStudy.complete(b, pos);
        for (var seal : Seal.values()) {
            if (!seal.name().equals(b.data.getString("prepared"))) continue;
            b.data.remove("prepared");
            boolean aligned = ChronicleRules.isNight(b.time()) && Math.floorMod(b.day(), 8) == seal.ordinal();
            int seconds = aligned ? 45 : 30;
            switch (seal) {
                case AMPLIFICATION -> PathPerks.give(p, DAMAGE_BOOST, seconds);
                case EXPANSION, BINDING -> {
                    for (var mob : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16))) {
                        if (seal == Seal.BINDING && GraveHost.bound(p, mob)) OracleBrew.restore(mob, aligned ? 12 : 8);
                        if (seal == Seal.EXPANSION && PathPerks.hostile(p, mob)) PathPerks.give(mob, GLOWING, seconds);
                    }
                }
                case PERSISTENCE -> PathPerks.give(p, DAMAGE_RESISTANCE, seconds * 2);
                case CONSERVATION -> {
                    if (offered > 0) {
                        var altar = AltarPower.nearest(p.serverLevel(), pos);
                        if (altar != null) altar.refundPower(Math.min(offered / 5, 100));
                    }
                }
                case CONCEALMENT -> PathPerks.give(p, INVISIBILITY, seconds);
                case SACRIFICE -> {
                    if (p.getHealth() > 2) {
                        p.setHealth(p.getHealth() - 2);
                        ExileEffects.add(p, new MobEffectInstance(ABSORPTION, seconds * 20, 1));
                    }
                }
                case ECHO -> ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(GYPSUM.item()));
            }
            FieldNotes.mark(b, "modifier");
        }
    }

    static void hit(Chronicle b, LivingEntity victim) {
        int hits = b.data.getInt("stitches");
        if (hits < 1 || b.remaining("hexAfter") > 0 || !(victim instanceof Mob mob)
                || !PathPerks.hostile(b.player, mob) || !b.player.hasLineOfSight(mob)) return;
        for (var hex : Hex.values()) {
            if (!hex.name().equals(b.data.getString("hex"))) continue;
            b.data.putInt("stitches", hits - 1);
            b.data.putLong("hexAfter", b.clock() + (Retinue.has(b, "Hex") ? 20 : 40));
            var p = b.player;
            switch (hex) {
                case MANACLES -> PathPerks.give(mob, MOVEMENT_SLOWDOWN, 5);
                case FRAILTY -> PathPerks.give(mob, WEAKNESS, 5);
                case VENOM -> PathPerks.give(mob, POISON, 4);
                case BEACON -> PathPerks.give(mob, GLOWING, 20);
                case CINDERS -> mob.setSecondsOnFire(4);
                case RIME -> mob.setTicksFrozen(mob.getTicksRequiredToFreeze() + 60);
                case SAPPING -> OracleBrew.restore(p, 2);
                case DISPEL -> mob.removeEffect(DAMAGE_BOOST);
                case SILENCE -> mob.setTarget(null);
                case BANISH -> mob.knockback(1.3, p.getX() - mob.getX(), p.getZ() - mob.getZ());
            }
            FieldNotes.mark(b, "hex");
        }
    }
}
