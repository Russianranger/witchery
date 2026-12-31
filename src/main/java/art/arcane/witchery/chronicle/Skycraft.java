package art.arcane.witchery.chronicle;

import art.arcane.witchery.entity.WitchBroom;
import art.arcane.witchery.familiar.FamiliarBinding;
import art.arcane.witchery.infusion.SymbolSpell;
import art.arcane.witchery.integration.ExileCombat;
import art.arcane.witchery.workshop.Fitting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.HitResult;

import java.util.Comparator;
import java.util.Locale;

import static art.arcane.witchery.infusion.SymbolSpell.*;
import static art.arcane.witchery.workshop.Fitting.*;

/** Character-owned memories. The actual equipped tool always performs the spell and pays its regular charge. */
public final class Skycraft {
    private Skycraft() {}
    static final int SLOTS = 8;
    enum Flight {
        QUIET(null, "Normal flight"),
        REAP(GLEANER_CHARM, "Look at a mature crop within reach to harvest once per second"),
        LANTERN(OWLSIGHT_CHARM, "Light the trail with a visible spark and reveal nearby enemies"),
        DIVE(SENTINEL_CHARM, "Spend one plain arrow per aimed strike while airborne, every 4 seconds"),
        SCREEN(DOWN_CHARM, "Intercept one incoming hostile arrow every 4 seconds");
        final Fitting fitting;
        final String text;
        Flight(Fitting fitting, String text) { this.fitting = fitting; this.text = text; }
    }

    // Every secondary sign must itself be learned through a real cast before it can modify another.
    enum Sign {
        NONE(null, "No secondary sign"),
        TIDE(AGUAMENTI, "Rain or immersion grants brief water breathing"),
        EMBER(INCENDIO, "Fire protection while under a hot sun or in an ultra-warm dimension"),
        LAMP(LUMOS, "Reveal visible enemies at night"),
        GALE(FLIPENDO, "A soft landing if the spell is cast in midair"),
        PARRY(IMPEDIMENTA, "Dispel one incoming enemy arrow in sight");
        final SymbolSpell glyph;
        final String text;
        Sign(SymbolSpell glyph, String text) { this.glyph = glyph; this.text = text; }
        boolean known(Chronicle b) { return glyph == null || rank(b, glyph) > 0; }
        static Sign from(String key) {
            for (var sign : values()) if (sign.name().equals(key)) return sign;
            return NONE;
        }
    }

    private static String title(SymbolSpell spell) {
        return spell == null ? "Empty" : spell.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
    static int rank(Chronicle b, SymbolSpell spell) {
        return spell != null && spell.lifetime() > 0 && !spell.isCurse()
                ? Math.min(3, Math.max(0, b.data.getInt("glyph_" + spell.name()))) : 0;
    }
    private static int slot(Chronicle b) {
        return Math.floorMod(b.data.getInt("quill"), SLOTS);
    }
    private static SymbolSpell read(Chronicle b, int i) {
        var spell = SymbolSpell.byId(b.data.getInt("folio" + i));
        return rank(b, spell) > 0 ? spell : null;
    }
    static void page(Ledger l) {
        var b = l.b;
        var p = l.p;
        if (p.getVehicle() instanceof WitchBroom broom && broom.pilotedBy(p)) {
            var gear = broom.getPickResult();
            var cargo = broom.cargo();
            var offered = p.getMainHandItem().getItem() instanceof FieldGrimoire ? p.getOffhandItem() : p.getMainHandItem();
            var pet = FamiliarBinding.nearby(p);
            l.row(broom.tandem() ? "Close passenger seat" : "Open passenger seat",
                    "Invite one empty-handed player or your familiar. Cargo and tandem are exclusive.",
                    "seat" + broom.getUUID() + broom.tandem(), cargo.isEmpty() && broom.getPassengers().size() == 1,
                    () -> broom.setTandem(p, !broom.tandem()));
            l.row("Board familiar", "Open the seat and bring your living familiar within four blocks.",
                    "pet" + (pet == null ? "" : pet.getUUID()), broom.tandem() && pet != null && !pet.isPassenger()
                            && pet.distanceToSqr(p) <= 16 && p.hasLineOfSight(pet) && broom.getPassengers().size() == 1,
                    () -> { if (!pet.startRiding(broom)) l.result = "The seat is occupied"; });
            l.row(cargo.isEmpty() ? "Stow other hand" : "Unload " + cargo.getCount() + " × " + cargo.getHoverName().getString(),
                    "One plain stack. Loaded or tandem brooms lose 25% top speed.",
                    "pack" + broom.getUUID() + cargo.isEmpty() + (cargo.isEmpty() ? offered.getItem() : cargo.getItem()),
                    !broom.tandem(), () -> {
                        if (!broom.transfer(p, offered)) l.result = "Choose a plain, stackable material";
                        else if (cargo.isEmpty()) l.mark("pannier");
                    });
            for (var mode : Flight.values()) {
                l.row((mode.name().equals(b.data.getString("skyMode")) ? "✓ " : "") + mode.name(),
                        (mode.fitting == null ? "" : mode.fitting.item().getDescription().getString() + " • ") + mode.text,
                        "fly" + mode, mode.fitting == null || Socket.CHARM.on(gear) == mode.fitting,
                        () -> b.data.putString("skyMode", mode.name()));
            }
        } else l.note("Flight • mount your own broom", "Manage a tandem seat, one cargo stack and four charm abilities while flying.");
        int slot = slot(b);
        l.note("Glyphs • hold still and release", "Learn by casting ordinary bolts. Select a slot and inscribe a learned bolt. Hold still for 6 ticks to fire, 20 to activate your paired sign. Use Wheel to switch.");
        for (int i = 0; i < SLOTS; i++) {
            int index = i;
            var stored = read(b, i);
            var sign = Sign.from(b.data.getString("sign" + i));
            l.row((i == slot ? "◆ " : "") + (i + 1) + "  " + title(stored) + (sign == Sign.NONE ? "" : " + " + sign),
                    stored == null ? "Choose this slot then inscribe a learned glyph below" :
                            "Power " + rank(b, stored) + " • base charge " + stored.baseCost() + " • " + sign.text,
                    "wheel" + i, true, () -> b.data.putInt("quill", index));
        }
        for (var mount : new Fitting.Socket[]{Fitting.Socket.CORE, Fitting.Socket.TIP}) {
            String id = "hold" + mount;
            boolean linked = b.data.getInt(id) == slot + 1;
            String other = "hold" + (mount == Fitting.Socket.CORE ? "TIP" : "CORE");
            l.row((linked ? "Unlink " : "Long hold • ") + mount + " • " + (slot + 1),
                    "Six ticks casts the glyph. Hold for one second to use the fitted working for two infusion.",
                    id + slot + linked, read(b,slot) != null && b.data.getInt(other) != slot + 1,
                    () -> b.data.putInt(id,linked ? 0 : slot + 1));
        }
        l.row("Erase slot " + (slot + 1), "Keep your knowledge and disable quick cast in this slot.",
                "erase" + slot, read(b, slot) != null, () -> {
                    b.data.remove("folio" + slot);
                    for (var hold : new String[]{"holdCORE","holdTIP"})
                        if (b.data.getInt(hold)==slot+1) b.data.remove(hold);
                    b.data.remove("sign" + slot);
                });
        for (var spell : SymbolSpell.values()) {
            if (spell.lifetime() <= 0 || spell.isCurse()) continue;
            int rank = rank(b, spell);
            l.row((rank > 0 ? "Inscribe " : "Study ") + title(spell) + " • " + spell.gestures().get(0),
                    rank == 0 ? "Cast this gesture successfully using infusion energy" :
                            "Save to slot " + (slot + 1) + " • rank " + rank + " • current branch fittings apply",
                    "write" + slot + "_" + spell.name(), rank > 0, () -> {
                        b.data.putInt("folio" + slot, spell.id());
                        b.data.remove("sign" + slot);
                    });
        }
        for (var sign : Sign.values()) {
            l.row("Pair " + sign + (sign.glyph == null ? "" : " • " + title(sign.glyph)), sign.text,
                    "pair" + slot + "_" + sign, read(b, slot) != null && sign.known(b) && sign.glyph != read(b, slot),
                    () -> b.data.putString("sign" + slot, sign.name()));
        }
    }

    public static void learn(ServerPlayer player, SymbolSpell spell, int power, ItemStack branch) {
        var b = Chronicle.get(player, false);
        if (b == null || spell.isCurse() || spell.lifetime() <= 0 || !Fitting.Tool.WAND.accepts(branch)) return;
        int old = rank(b, spell);
        if (old < power) {
            b.data.putInt("glyph_" + spell.name(), Math.min(3, power));
            b.notifyPlayer("Learned " + title(spell) + " • Ledger / Flight and glyphs");
            if (old == 0) FieldNotes.mark(b, "learnGlyph");
        }
        if (b.data.getInt("castingSign") == spell.id()) {
            b.data.remove("castingSign");
            apply(b, Sign.from(b.data.getString("sign" + slot(b))));
        }
    }

    public static boolean quick(ServerPlayer p, ItemStack branch, int held) {
        if (held < 6 || !Fitting.Tool.WAND.accepts(branch)) return false;
        var b = Chronicle.get(p, false);
        if (b == null) return false;
        var spell = read(b, slot(b));
        if (spell == null) return false;
        if (b.remaining("skyWait") > 0) return true;
        if (held >= 20) for (var mount : new Fitting.Socket[]{Fitting.Socket.CORE, Fitting.Socket.TIP}) {
            Fitting part = mount.on(branch);
            if (b.data.getInt("hold"+mount) != slot(b)+1 || part == null || Oath.read(part.name()) == null) continue;
            if (art.arcane.witchery.infusion.InfusionEnergy.canSpend(p,2) && new OathPlay(p,b.data).fitting(part.id)) {
                art.arcane.witchery.infusion.InfusionEnergy.spend(p,2);
                b.data.putLong("skyWait",b.clock()+30);
            }
            return true;
        }
        b.data.putLong("skyWait", b.clock() + 30);
        if (held >= 20) b.data.putInt("castingSign", spell.id());
        try {
            spell.cast(p.serverLevel(), p, rank(b, spell), branch);
        } finally {
            b.data.remove("castingSign");
        }
        return true;
    }

    private static void apply(Chronicle b, Sign sign) {
        var p = b.player;
        if (sign == Sign.NONE || !sign.known(b) || b.remaining("signWait") > 0) return;
        switch (sign) {
            case TIDE -> {
                if (!p.isInWaterOrRain()) return;
                p.clearFire();
                PathPerks.give(p, MobEffects.WATER_BREATHING, 8);
            }
            case EMBER -> {
                if (!p.level().dimensionType().ultraWarm() && (!p.level().isDay() ||
                        !p.level().canSeeSky(p.blockPosition()) || p.level().isRaining())) return;
                PathPerks.give(p, MobEffects.FIRE_RESISTANCE, 4);
            }
            case LAMP -> {
                if (!p.level().isNight()) return;
                reveal(p);
            }
            case GALE -> {
                if (p.onGround()) return;
                PathPerks.give(p, MobEffects.SLOW_FALLING, 4);
            }
            case PARRY -> { if (!parry(p)) return; }
            default -> { return; }
        }
        b.data.putLong("signWait", b.clock() + 120);
        p.serverLevel().sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getEyeY(), p.getZ(), 14, 0.6, 0.3, 0.6, 0.2);
        FieldNotes.mark(b, "pairedSign");
    }

    static boolean parry(ServerPlayer p) {
        for (var arrow : p.serverLevel().getEntitiesOfClass(AbstractArrow.class, p.getBoundingBox().inflate(6))) {
            if (arrow instanceof ThrownTrident || !(arrow.getOwner() instanceof Mob shooter)
                    || !PathPerks.hostile(p, shooter) || !p.hasLineOfSight(arrow)
                    || arrow.getDeltaMovement().dot(p.getEyePosition().subtract(arrow.position())) <= 0) continue;
            p.serverLevel().sendParticles(ParticleTypes.CRIT, arrow.getX(), arrow.getY(), arrow.getZ(), 8, .2, .2, .2, .2);
            arrow.discard();
            return true;
        }
        return false;
    }
    private static void reveal(ServerPlayer p) {
        p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(9), m ->
                PathPerks.hostile(p, m) && p.hasLineOfSight(m)).stream().limit(4)
                .forEach(m -> PathPerks.give(m, MobEffects.GLOWING, 3));
    }
    public static void flight(ServerPlayer p, WitchBroom broom, Fitting charm) {
        if (charm == null || !broom.pilotedBy(p)) return;
        var b = Chronicle.get(p, false);
        if (b == null) return;
        for (var mode : Flight.values()) {
            if (mode.fitting != charm || !mode.name().equals(b.data.getString("skyMode"))) continue;
            switch (mode) {
                case REAP -> harvest(b);
                case LANTERN -> {
                    p.serverLevel().sendParticles(ParticleTypes.END_ROD, broom.getX(), broom.getY(), broom.getZ(), 3, .15, .1, .15, .01);
                    reveal(p);
                }
                case SCREEN -> {
                    if (b.remaining("screenWait") == 0 && parry(p)) b.data.putLong("screenWait", b.clock() + 80);
                }
                case DIVE -> dive(b, broom);
                default -> { }
            }
        }
    }
    private static void harvest(Chronicle b) {
        var p = b.player;
        if (!p.mayBuild() || p.isCreative() || p.isUsingItem()) return;
        var eye = p.getEyePosition();
        var hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(4)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        var pos = hit.getBlockPos();
        if (hit.getType() != HitResult.Type.BLOCK || !p.level().mayInteract(p, pos)
                || !p.canReach(pos, 0) || !p.level().hasChunkAt(pos)) return;
        var state = p.level().getBlockState(pos);
        if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state) && p.gameMode.destroyBlock(pos))
            FieldNotes.mark(b, "flyHarvest");
    }
    private static void dive(Chronicle b, WitchBroom broom) {
        var p = b.player;
        if (broom.onGround() || b.remaining("diveWait") > 0 || broom.getDeltaMovement().horizontalDistanceSqr() < .01) return;
        var enemy = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16),
                mob -> PathPerks.hostile(p, mob) && p.canAttack(mob) && p.hasLineOfSight(mob)
                        && p.distanceToSqr(mob) <= 256 && mob.getEyePosition().subtract(p.getEyePosition())
                        .normalize().dot(p.getLookAngle()) > .94).stream().min(Comparator.comparingDouble(p::distanceToSqr));
        if (enemy.isEmpty()) return;
        for (var stack : p.getInventory().items) {
            if (!stack.is(Items.ARROW) || stack.hasTag()) continue;
            stack.shrink(1);
            b.data.putLong("diveWait", b.clock() + 80);
            ExileCombat.strike(ExileCombat.Channel.FLIGHT, p, enemy.get(), "Shadow", 4, b.character.inPack() ? b.character.level() : 1);
            var end = enemy.get().getEyePosition();
            for (int i = 1; i <= 14; i++) {
                var at = p.getEyePosition().lerp(end, i / 14.0);
                p.serverLevel().sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
            return;
        }
    }
}
