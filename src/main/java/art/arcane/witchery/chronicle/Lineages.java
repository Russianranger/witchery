package art.arcane.witchery.chronicle;

import art.arcane.witchery.integration.ExileHealth;
import art.arcane.witchery.lycanthropy.Lycanthropy;
import art.arcane.witchery.registry.WitcheryItems;
import art.arcane.witchery.vampirism.Vampirism;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import static art.arcane.witchery.chronicle.ChronicleRules.*;
import static art.arcane.witchery.chronicle.ChronicleRules.Path.*;
import static art.arcane.witchery.chronicle.PathPerks.give;
import static art.arcane.witchery.item.WitcheryIngredient.*;
import static net.minecraft.world.effect.MobEffects.*;

final class Lineages {
    enum Weave {
        BARK("Living Bark", null), BLOOD("Bloodwoven", Deed.FEED), BONE("Bonebound", Deed.UNDEAD),
        MOON("Moonhide", Deed.WOLF), SILK("Witchsilk", Deed.RITE), EMBER("Infernal", Deed.INFERNAL),
        DREAM("Dreamweave", Deed.DREAM), THORN("Thornheart", Deed.HERB), GLASS("Mirrorsteel", Deed.NIGHT);
        final String title;
        final Deed deed;
        Weave(String title, Deed deed) { this.title = title; this.deed = deed; }
        Item ingredient() {
            return switch (this) {
                case BARK -> WitcheryItems.BARK_GRAFT.get();
                case BLOOD -> Items.REDSTONE;
                case BONE -> Items.BONE_BLOCK;
                case MOON -> Items.RABBIT_HIDE;
                case SILK -> Items.COBWEB;
                case EMBER -> Items.BLAZE_ROD;
                case DREAM -> WitcheryItems.LUCID_THREAD.get();
                case THORN -> Items.CACTUS;
                case GLASS -> WitcheryItems.PRISM_SHARD.get();
            };
        }
    }
    enum Calling {
        KNIGHT(VAMPIRE, "Blood Knight", "Resistance"), SOVEREIGN(VAMPIRE, "Sovereign", "Weaken nearby enemies"),
        MAGE(VAMPIRE, "Blood Mage", "Regenerate and absorb"), STALKER(VAMPIRE, "Stalker", "Vanish and sprint"),
        ALPHA(WOLF, "Alpha", "Heal and inspire your wolves"), BERSERKER(WOLF, "Berserker", "Strength and haste"),
        DRUID(WOLF, "Moon Druid", "Regenerate and cleanse"), APEX(WOLF, "Apex", "Speed, jump and mark prey");
        final Path path;
        final String title, boon;
        Calling(Path path, String title, String boon) { this.path = path; this.title = title; this.boon = boon; }
    }
    enum Patron {
        EMBERS(Items.BLAZE_POWDER, "Fire resistance"), SOULS(Items.SOUL_SAND, "Regeneration"),
        SECRETS(Items.LAPIS_LAZULI, "Reveal nearby foes"), DESIRE(Items.GOLD_INGOT, "Luck and 5% trade discount"),
        TORMENT(Items.GHAST_TEAR, "Strength and weakness on foes");
        final Item fee;
        final String boon;
        Patron(Item fee, String boon) { this.fee = fee; this.boon = boon; }
    }
    static final String KEY = "WitcheryLining";
    static ItemStack chest(Chronicle b) { return b.player.getItemBySlot(EquipmentSlot.CHEST); }
    static CompoundTag lining(Chronicle b) { return chest(b).getTagElement(KEY); }
    static int tier(CompoundTag tag) { return Math.min(5, Math.max(1, tag.getInt("growth"))); }
    static void page(Ledger l) {
        var b = l.b;
        var d = b.data;
        if (l.section == Ledger.Section.WEAVE) {
            var belt = b.player.getItemBySlot(EquipmentSlot.LEGS);
            if (belt.getItem() instanceof art.arcane.witchery.item.BarkBeltItem)
                l.note("Bark Belt • graft " + art.arcane.witchery.item.BarkBeltItem.grade(belt) + "/3",
                        art.arcane.witchery.item.BarkBeltItem.visibleCharges(b.player) + " charges • stand on natural ground to regrow. Graft at a powered altar.");
            ItemStack piece = chest(b);
            if (!(piece.getItem() instanceof ArmorItem)) { l.note("Equip chest armour", "Fit a lining at a Soul Forge."); return; }
            var tag = lining(b);
            if (tag != null) {
                l.note(tag.getString("name") + " • growth " + tier(tag), "Shield " + tag.getInt("shield") + "/" + 4 * tier(tag));
                if (Weave.BARK.title.equals(tag.getString("name"))) {
                    int wait = b.remaining("wounded");
                    l.note(wait > 0 ? "Recovering • " + wait + "s" : "Living Bark • root on foot",
                            "Stand still to regrow. Combat interrupts growth for five seconds. Choose a habit at growth 5.");
                    if (tier(tag) == 5) {
                        boolean trail = tag.getBoolean("trail");
                        l.row(trail ? "Walking bark" : "Deep roots", "Switch at the Soul Forge • walk for half recovery or root on soil for double.",
                                "habit" + trail, Homestead.linked(b, EstateStation.Kind.SOUL_FORGE),
                                () -> tag.putBoolean("trail", !trail));
                    }
                }
                int cost = 1 << tier(tag);
                l.row("Cultivate • " + cost + " amethyst shards", "Spend stored shield to grow. Requires a full shield and Soul Forge.",
                        "grow" + tag.getString("name") + tier(tag), tier(tag) < 5 && tag.getInt("shield") >= 4 * tier(tag)
                                && Homestead.linked(b, EstateStation.Kind.SOUL_FORGE), () -> {
                            if (!l.pay(Items.AMETHYST_SHARD, cost)) return;
                            tag.putInt("growth", tier(tag) + 1);
                            tag.putInt("shield", 0);
                            l.mark("grow");
                        });
                l.row("Remove lining", "Costs one flint. Permanently loses growth.", "strip" + tag.getString("name") + tier(tag),
                        Homestead.linked(b, EstateStation.Kind.SOUL_FORGE), () -> {
                            if (l.pay(Items.FLINT, 1)) piece.removeTagKey(KEY);
                        });
                return;
            }
            for (var weave : Weave.values()) {
                l.row(weave.title, "Soul Forge • 1 " + weave.ingredient().getDescription().getString()
                                + " • charge by " + (weave.deed == null ? "standing still" : weave.deed),
                        "line" + weave, Homestead.linked(b, EstateStation.Kind.SOUL_FORGE), () -> {
                            if (!l.pay(weave.ingredient(), 1)) return;
                            var installed = piece.getOrCreateTagElement(KEY);
                            installed.putString("name", weave.title);
                            installed.putInt("growth", 1);
                            l.mark("lining");
                        });
            }
        } else if (l.section == Ledger.Section.BLOOD) {
            Sanctum.page(l);
            l.note("Blood and moon • Rage " + d.getInt("rage") + "/5", "Active path at rank 3 • 1 blood or 1 rage per attack boon • 15s cooldown");
            for (var c : Calling.values()) {
                boolean selected = d.getString("call" + c.path).equals(c.name());
                l.row((selected ? "★ " : "") + c.title, c.path.title + " • " + c.boon + " • change for 2 amethyst shards",
                        "call" + c, !selected && eligible(b, c.path), () -> {
                            if (!l.pay(Items.AMETHYST_SHARD, 2)) return;
                            d.putString("call" + c.path, c.name());
                            l.mark("calling" + c.path);
                        });
            }
        } else {
            int debt = d.getInt("debt");
            boolean ready = b.active() == DEMONOLOGIST && b.available(DEMONOLOGIST);
            String name = d.getString("patron");
            Sanctum.terms(l, name, ready);
            String terms = d.getString("terms" + name);
            int due = "Subjugate".equals(terms) ? 2 : 1;
            long wait = "Subjugate".equals(terms) ? 600 : "Loyal".equals(terms) ? 1800 : 1200;
            l.note(name.isEmpty() ? "No patron" : name + " • debt " + debt + "/3",
                    "Sign at a Binding Chamber. Each boon incurs a debt. Demon trades repay one.");
            if (!name.isEmpty()) l.note("Local service • repay one debt on settlement", switch (name) {
                case "EMBERS" -> "Burn a spirit offering during the commission.";
                case "SOULS" -> "Settle a village watch.";
                case "SECRETS" -> "Resolve a contract with Tracker or Oracle.";
                case "DESIRE" -> "Deliver a courier parcel.";
                default -> "Complete a storm commission.";
            });
            for (var patron : Patron.values()) {
                boolean signed = patron.name().equals(name);
                String price = patron.fee.getDescription().getString();
                if (signed) {
                    l.row("Invoke " + name, patron.boon + " • lasts 60s • " + due + " debt • " + wait / 20 + "s wait", "invoke" + patron + debt,
                            ready && debt + due <= OathBook.debtLimit(d) && b.remaining("pactEnd") == 0, () -> {
                                d.putInt("debt", debt + due);
                                d.putLong("pactEnd", b.clock() + wait);
                                boon(b, patron);
                                l.mark("invoke");
                            });
                    l.row("Offer " + price, "Pay one debt", "pay" + patron + debt, debt > 0 && ready, () -> {
                        if (l.pay(patron.fee, 1)) repay(b);
                    });
                } else l.row("Pledge to " + patron, patron.boon + " • 2 " + price + " • clear debt first",
                        "pledge" + patron, ready && Homestead.linked(b, EstateStation.Kind.BINDING_CHAMBER)
                                && OathBook.canChangePatron(d,b.clock()) && b.remaining("pactEnd") == 0, () -> {
                            if (!l.pay(patron.fee, 2)) return;
                            d.putString("patron", patron.name());
                            d.remove("witnessFee"); d.remove("witnessName");
                            l.mark("pact");
                        });
            }
        }
    }
    static boolean eligible(Chronicle b, Path path) {
        return b.active() == path && b.available(path) && path.rank(b.training(path)) >= 3;
    }
    static void repay(Chronicle b) {
        if (b.data.getInt("debt") < 1) return;
        b.data.putInt("debt", b.data.getInt("debt") - 1);
        String name = b.data.getString("patron");
        if (!name.isEmpty()) {
            b.data.putInt("honour" + name, Math.min(999, b.data.getInt("honour" + name) + 1));
            if ("Loyal".equals(b.data.getString("terms" + name))) Adventures.earn(b, Adventures.Court.INFERNAL, 1);
        }
        FieldNotes.mark(b, "repay");
    }
    static void boon(Chronicle b, Patron patron) {
        var p = b.player;
        switch (patron) {
            case EMBERS -> give(p, FIRE_RESISTANCE, 60);
            case SOULS -> give(p, REGENERATION, 60);
            case SECRETS -> reveal(b, true);
            case DESIRE -> give(p, LUCK, 60);
            case TORMENT -> { give(p, DAMAGE_BOOST, 60); reveal(b, false); }
        }
    }
    static void reveal(Chronicle b, boolean glow) {
        var p = b.player;
        for (var mob : p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(12),
                m -> PathPerks.hostile(p, m))) give(mob, glow ? GLOWING : WEAKNESS, glow ? 60 : 12);
    }

    static void tick(Chronicle b) {
        var tag = lining(b);
        if (tag == null || !Weave.BARK.title.equals(tag.getString("name"))) return;
        var p = b.player;
        boolean rooted = p.onGround() && !p.isPassenger() && !p.isFallFlying() && tag.contains("x")
                && p.distanceToSqr(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z")) < 0.01;
        tag.putDouble("x", p.getX());
        tag.putDouble("y", p.getY());
        tag.putDouble("z", p.getZ());
        if (b.remaining("wounded") > 0) return;
        boolean trail = tier(tag) == 5 && tag.getBoolean("trail");
        if (rooted) {
            boolean soil = p.level().getBlockState(p.blockPosition().below()).is(net.minecraft.tags.BlockTags.DIRT);
            charge(tag, FieldRules.bark(true, tier(tag) == 5, trail, soil, false));
        } else if (trail && p.onGround() && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying) {
            boolean step = tag.getBoolean("step");
            tag.putBoolean("step", !step);
            charge(tag, FieldRules.bark(false, true, true, false, step));
        }
    }
    static void charge(CompoundTag tag, int amount) {
        tag.putInt("shield", Math.min(tier(tag) * 4, tag.getInt("shield") + amount));
    }
    static void deed(Chronicle b, Deed deed) {
        if (deed == Deed.WOLF && b.active() == WOLF && b.available(WOLF)) {
            b.data.putInt("rage", Math.min(5, b.data.getInt("rage") + 1));
            Sanctum.hunt(b);
        }
        var tag = lining(b);
        if (tag == null) return;
        for (var weave : Weave.values()) if (deed == weave.deed && weave.title.equals(tag.getString("name")))
            charge(tag, switch (deed) { case DREAM, NIGHT, RITE -> 8; default -> 3; });
    }
    static void protect(Chronicle b, LivingHurtEvent e) {
        var tag = lining(b);
        if (tag == null || !(e.getSource().getEntity() instanceof LivingEntity attacker)
                || e.getAmount() <= 0 || !PathPerks.hostile(b.player, attacker)) return;
        b.data.putLong("wounded", b.clock() + 100);
        float wound = ExileHealth.wound(e);
        int absorbed = Math.min(Math.max(0, tag.getInt("shield")), Math.min(tier(tag) + 1, (int) Math.ceil(wound)));
        if (absorbed == 0) return;
        tag.putInt("shield", tag.getInt("shield") - absorbed);
        ExileHealth.settle(e, wound - absorbed);
        String type = tag.getString("name");
        if (Weave.THORN.title.equals(type)) give(attacker, POISON, 3);
        if (Weave.GLASS.title.equals(type)) give(attacker, GLOWING, 10);
        if (Weave.EMBER.title.equals(type)) attacker.setSecondsOnFire(3);
        if (Weave.BONE.title.equals(type)) give(attacker, WEAKNESS, 3);
        if (Weave.DREAM.title.equals(type)) give(b.player, INVISIBILITY, 2);
        if (Weave.SILK.title.equals(type)) give(attacker, MOVEMENT_SLOWDOWN, 3);
        if (Weave.MOON.title.equals(type)) give(b.player, MOVEMENT_SPEED, 3);
        if (Weave.BLOOD.title.equals(type) && absorbed >= 3) OracleBrew.restore(b.player, 1);
    }
    static void hit(Chronicle b, LivingEntity target) {
        var p = b.player;
        if (Retinue.has(b, "Venom")) give(target, POISON, 2);
        Path path = b.active();
        if (path != WOLF && path != VAMPIRE || !eligible(b, path) || b.remaining("callingWait") > 0) return;
        for (var calling : Calling.values()) {
            if (calling.path != path || !calling.name().equals(b.data.getString("call" + path))) continue;
            if (path == WOLF) {
                if (!Lycanthropy.isShifted(p) || b.data.getInt("rage") < 1) return;
                b.data.putInt("rage", b.data.getInt("rage") - 1);
            } else if (!Vampirism.drawBlood(p, 1)) return;
            b.data.putLong("callingWait", b.clock() + 300);
            switch (calling) {
                case KNIGHT -> give(p, DAMAGE_RESISTANCE, 8);
                case SOVEREIGN -> reveal(b, false);
                case MAGE -> { give(p, REGENERATION, 6); give(p, ABSORPTION, 10); }
                case STALKER -> { give(p, INVISIBILITY, 5); give(p, MOVEMENT_SPEED, 7); }
                case ALPHA -> {
                    for (var wolf : p.level().getEntitiesOfClass(Wolf.class, p.getBoundingBox().inflate(16),
                            w -> p.getUUID().equals(w.getOwnerUUID()))) {
                        OracleBrew.restore(wolf, 4);
                        give(wolf, DAMAGE_BOOST, 10);
                    }
                }
                case BERSERKER -> { give(p, DAMAGE_BOOST, 8); give(p, DIG_SPEED, 8); }
                case DRUID -> { p.removeEffect(POISON); give(p, REGENERATION, 8); }
                case APEX -> { give(p, MOVEMENT_SPEED, 10); give(p, JUMP, 10); give(target, GLOWING, 10); }
            }
            FieldNotes.mark(b, "trigger" + path);
        }
    }
}
