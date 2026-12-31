package art.arcane.witchery.chronicle;

import art.arcane.witchery.entity.ThrownBrew;
import art.arcane.witchery.item.LeonardsUrnItem;
import art.arcane.witchery.item.WitcheryIngredient;
import art.arcane.witchery.world.DreamTravel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;

import static art.arcane.witchery.chronicle.Divination.Lesson;
import static art.arcane.witchery.chronicle.EstateStation.Kind.BINDING_CHAMBER;

/** One discipline at a time. No projectile cloning, extra applications or bottle extraction. */
public final class UrnArts {
    private UrnArts() {}
    public enum Art {
        PLAIN("Plain", null, "Original flight and cost"),
        NEEDLE("Needle", Lesson.SIGHT, "50% faster shot • costs 2 extra infusion"),
        SHELTER("Shelter", Lesson.WAX, "3s resistance on cast • 15s recovery"),
        CADENCE("Cadence", Lesson.RIME, "Alternate wells within 6s for 25% off • minimum 4"),
        KINDRED("Kindred", null, "Two different wells within 6s heal you, your familiar and up to five bound undead • 12s recovery");

        final String title, detail;
        final Lesson lesson;
        Art(String title, Lesson lesson, String detail) {
            this.title = title;
            this.lesson = lesson;
            this.detail = detail;
        }

        boolean available(Chronicle b) {
            if (this == KINDRED) return b.data.getBoolean("urnPact");
            return lesson == null || lesson.learned(b);
        }
    }

    public static int charge(ServerPlayer player, int base, art.arcane.witchery.workshop.Fitting core) {
        var worship = player.getEffect(art.arcane.witchery.registry.WitcheryEffects.WORSHIP.get());
        int cost = Math.max(4, worship == null ? base * 2
                : worship.getAmplifier() == 0 ? base + (base + 1) / 2 : base);
        return core == art.arcane.witchery.workshop.Fitting.ALEMBIC_CORE ? Math.max(4, cost - cost / 3) : cost;
    }

    static void page(Ledger l, boolean focus, int lessons) {
        var b = l.b;
        ItemStack urn = LeonardsUrnItem.active(l.p);
        var selected = chosen(b);
        l.note("Urn • " + selected.title, urn.isEmpty() ? "Defeat Leonard to obtain an urn. Carry it to select a discipline."
                : "Open the urn to select a well. Sneak-use in your main hand with a Mystic Branch in your off hand.");
        if (!urn.isEmpty()) {
            var core = art.arcane.witchery.workshop.Fitting.Socket.CORE.on(l.p.getOffhandItem());
            for (int i = 0; i <= LeonardsUrnItem.tier(urn); i++) {
                var mixture = LeonardsUrnItem.splash(LeonardsUrnItem.readSpell(l.p, i));
                if (mixture == null) continue;
                int normal = charge(l.p, mixture.used(), core);
                var cast = prepare(l.p, i, normal);
                l.note("Well " + (i + 1) + " • " + cast.cost() + " infusion now",
                        "Offhand core and Worship included • " + (selected == Art.CADENCE
                        ? normal == 4 ? "Already at the minimum of four" : "Alternating within 6s saves " + (normal - Math.max(4, normal - normal / 4))
                        : selected.title));
            }
        }
        boolean pact = b.data.getBoolean("urnPact");
        if (!pact) l.row("Bind the Kindred pact", "All 3 lessons • two-well urn • linked Binding Chamber • spend 1 Demon Heart",
                "urnPact", focus && lessons == 3 && LeonardsUrnItem.tier(urn) >= 1 && Homestead.linked(b, BINDING_CHAMBER),
                () -> {
                    if (!l.pay(WitcheryIngredient.DEMON_HEART.item(), 1)) return;
                    b.data.putBoolean("urnPact", true);
                    l.mark("urnPact");
                });
        for (var art : Art.values()) {
            boolean learned = art.available(b);
            String need = learned ? "" : art.lesson == null ? "Needs pact • " : art.lesson.title + " lesson • ";
            l.row((selected == art ? "Active • " : "Attune • ") + art.title, need + art.detail, "urn" + art,
                    focus && learned && !urn.isEmpty() && art != selected, () -> {
                        b.data.putString("urnArt", art.name());
                        b.data.remove("urnBeat");
                        if (art != Art.PLAIN) l.mark("urnArt");
                    });
        }
        l.note("Alternate wells", "Use another urn as a crafting ingredient to add its first well. Four maximum. The offhand urn takes priority over inventory.");
    }

    static Art chosen(Chronicle b) {
        if (b != null) for (var art : Art.values())
            if (art.name().equals(b.data.getString("urnArt")) && art.available(b)) return art;
        return Art.PLAIN;
    }

    public record Cast(Art art, int cost, int well, boolean alternate) {
        public void aim(ThrownBrew shot) {
            if (art == Art.NEEDLE) shot.setDeltaMovement(shot.getDeltaMovement().scale(1.5));
        }

        public void paid(ServerPlayer player) {
            var b = Chronicle.get(player, false);
            if (b == null || DreamTravel.isSpiritWalking(player) || chosen(b) != art) return;
            FieldNotes.mark(b, "urnShot");
            if (art == Art.SHELTER && b.remaining("urnShelter") == 0) {
                OracleBrew.grant(player, MobEffects.DAMAGE_RESISTANCE, 60, 0);
                b.data.putLong("urnShelter", b.clock() + 300);
            }
            if (art == Art.KINDRED && alternate && b.remaining("urnHeal") == 0) {
                OracleBrew.restore(player, 3);
                OracleBrew.chorus(player, 5);
                b.data.putLong("urnHeal", b.clock() + 240);
                FieldNotes.mark(b, "urnChorus");
            }
            b.data.putLong("urnBeat", b.clock() + 120);
            b.data.putInt("urnWell", well);
        }
    }

    public static Cast prepare(ServerPlayer player, int well, int cost) {
        var b = DreamTravel.isSpiritWalking(player) ? null : Chronicle.get(player, false);
        var art = chosen(b);
        boolean alternate = b != null && b.remaining("urnBeat") > 0 && b.data.getInt("urnWell") != well;
        if (art == Art.NEEDLE) cost += 2;
        if (art == Art.CADENCE && alternate) cost = Math.max(4, cost - cost / 4);
        return new Cast(art, cost, well, alternate);
    }
}
