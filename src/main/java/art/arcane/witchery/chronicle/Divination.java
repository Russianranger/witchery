package art.arcane.witchery.chronicle;

import art.arcane.witchery.block.entity.CrystalBallBlockEntity;
import art.arcane.witchery.entity.BabaYaga;
import art.arcane.witchery.item.WitchClothingItem;
import art.arcane.witchery.network.WitcheryNetwork;
import art.arcane.witchery.power.AltarPower;
import art.arcane.witchery.prediction.Predictions;
import art.arcane.witchery.registry.WitcheryEffects;
import art.arcane.witchery.registry.WitcheryEntities;
import art.arcane.witchery.registry.WitcheryItems;
import art.arcane.witchery.world.DreamTravel;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import static art.arcane.witchery.chronicle.EstateStation.Kind.*;

/** A crystal is a short-range focus. Lessons and urn disciplines follow the active character.
 * The original fortune and fortune-teller attunement still belong to the Minecraft player. */
public final class Divination {
    private Divination() {}

    enum Lesson {
        SIGHT("Glass", Items.AMETHYST_SHARD, "Weave an omen • Needle throws faster"),
        WAX("Wax", Items.HONEYCOMB, "Seal a curse • Shelter protects you"),
        RIME("Frost", Items.PACKED_ICE, "Still Hour or tithe vision • Cadence saves infusion");
        final String title, boon;
        final Item fee;
        Lesson(String title, Item fee, String boon) { this.title = title; this.fee = fee; this.boon = boon; }
        String key() { return "lesson_" + name(); }
        boolean learned(Chronicle b) { return b.data.getBoolean(key()); }
    }

    public static void open(ServerPlayer player, BlockPos at) {
        if (!at.closerToCenterThan(player.position(), 6) || !player.level().hasChunkAt(at)
                || !(player.level().getBlockEntity(at) instanceof CrystalBallBlockEntity)) return;
        if (!player.mayInteract(player.level(), at) || DreamTravel.isSpiritWalking(player)) return;
        var b = Chronicle.get(player, true);
        if (b == null) {
            player.displayClientMessage(Component.literal("The Field Grimoire needs an active character."), true);
            return;
        }
        b.data.putLong("glassAt", at.asLong());
        b.data.putString("glassDim", Homestead.dimension(b));
        FieldNotes.mark(b, "findGlass");
        WitcheryNetwork.sendLedger(player, new Ledger(b, Ledger.Section.GLASS).view());
    }

    public static boolean teach(ServerPlayer player, BabaYaga teacher, ItemStack held) {
        if (teacher.level() != player.level() || !teacher.isAlive() || !teacher.isOwnedBy(player) || teacher.distanceToSqr(player) > 36
                || DreamTravel.isSpiritWalking(player)) return false;
        var b = Chronicle.get(player, true);
        if (b == null || !teacher.teaches(b.character.key())) return false;
        for (var lesson : Lesson.values()) {
            if (!held.is(lesson.fee) || held.hasTag()) continue;
            if (lesson.learned(b)) {
                b.notifyPlayer("You know the " + lesson.title + " lesson. Keep your offering.");
                return true;
            }
            held.shrink(1);
            b.data.putBoolean(lesson.key(), true);
            FieldNotes.mark(b, lesson.key());
            b.notifyPlayer("Baba Yaga teaches " + lesson.title + " • " + lesson.boon);
            WitcheryNetwork.sendPredictionArrival(player.serverLevel(), teacher.position());
            return true;
        }
        b.notifyPlayer("Baba Yaga asks for an amethyst shard, honeycomb and packed ice. Offer each by hand.");
        return true;
    }

    static CrystalBallBlockEntity focus(Chronicle b) {
        var p = b.player;
        var level = p.serverLevel();
        if (!b.data.contains("glassAt") || !Homestead.dimension(b).equals(b.data.getString("glassDim"))
                || DreamTravel.isSpiritWalking(p)) return null;
        var pos = BlockPos.of(b.data.getLong("glassAt"));
        if (!pos.closerToCenterThan(p.position(), 6) || !level.hasChunkAt(pos)
                || !p.mayInteract(level, pos) || level.hasNeighborSignal(pos)) return null;
        return level.getBlockEntity(pos) instanceof CrystalBallBlockEntity ball ? ball : null;
    }

    private static boolean master(Chronicle b) {
        return Predictions.attuned(b.player)
                || WitchClothingItem.style(b.player.getItemBySlot(EquipmentSlot.HEAD)) == WitchClothingItem.Style.BABA_HAT;
    }

    static void page(Ledger l) {
        var b = l.b;
        var ball = focus(b);
        var p = l.p;
        boolean active = ball != null && master(b);
        boolean night = p.level().dimension() == Level.OVERWORLD && p.level().isNight();
        boolean clear = Predictions.clear(p);
        int lessons = 0;
        for (var lesson : Lesson.values()) if (lesson.learned(b)) lessons++;
        String status = ball == null ? "Use your book on a crystal ball. Stay within 6 blocks. Remove redstone."
                : !active ? "Complete the Rite of the Crystal Ball or wear Baba’s Hat."
                : Predictions.forecast(p);
        l.note("Crystal ball • " + lessons + "/3 lessons"
                + (active && !ball.ready(p.level().getGameTime()) ? " • recharging" : ""), status);
        int wait = b.remaining("inviteAfter");
        l.row("Invite Baba Yaga • 90 seconds", wait > 0 ? "Next visit in " + wait + "s"
                        : "Overworld night • pumpkin pie + 500 power • leave space around you. Peaceful prevents visits.",
                "inviteBaba", active && night && wait == 0 && p.level().getDifficulty() != Difficulty.PEACEFUL,
                () -> invoke(l, ball, Items.PUMPKIN_PIE, 500, () -> invite(b)));
        for (var lesson : Lesson.values()) {
            l.note(lesson.title + (lesson.learned(b) ? " • learned" : " • offer " + lesson.fee.getDescription().getString()),
                    lesson.learned(b) ? lesson.boon : "Use this item on your friendly Baba Yaga. " + lesson.boon);
        }

        int fee = Homestead.linked(b, OBSERVATORY) ? 250 : 500;
        int rest = b.remaining("weaveAfter");
        for (var thread : Predictions.Fortune.values()) {
            l.row("Weave • " + thread.name, !clear ? "Resolve your current reading first. " + Predictions.forecast(p)
                            : rest > 0 ? "Weave again in " + rest + "s"
                            : "Glass lesson • 1 Lucid Thread + " + fee + " power • personal reading, shared across characters",
                    "weave" + thread, active && Lesson.SIGHT.learned(b) && clear && rest == 0,
                    () -> invoke(l, ball, WitcheryItems.LUCID_THREAD.get(), fee, () -> {
                        if (!Predictions.weave(p, thread)) return false;
                        b.data.putLong("weaveAfter", b.clock() + 12000);
                        l.mark("weaveOmen");
                        l.result = Predictions.forecast(p);
                        return true;
                    }));
        }
        l.row("Press a wax seal", "Wax lesson • honeycomb + 250 power • stop one boss curse in 5 min",
                "pressWax", active && Lesson.WAX.learned(b) && !p.hasEffect(WitcheryEffects.WAX_SEAL.get()),
                () -> invoke(l, ball, Items.HONEYCOMB, 250, () -> {
                    OracleBrew.grant(p, WitcheryEffects.WAX_SEAL.get(), 6000, 0);
                    if (!p.hasEffect(WitcheryEffects.WAX_SEAL.get())) return false;
                    l.mark("pressWax");
                    return true;
                }));
        boolean vacant = b.remaining("stillHour") == 0 && b.remaining("titheVision") == 0;
        l.row("Still Hour • " + b.remaining("stillHour") + "s",
                "Frost • packed ice and 500 power. Sneak at direct Rimeglass impact to shelter a zombie villager for 45s. Normal splash gives 12s.",
                "stillHour", active && Lesson.RIME.learned(b) && vacant,
                () -> invoke(l, ball, Items.PACKED_ICE, 500, () -> {
                    b.data.putLong("stillHour", b.clock() + 12000);
                    l.mark("stillHour");
                    return true;
                }));
        if (!vacant) {
            long expiry = Math.max(b.data.getLong("stillHour"), b.data.getLong("titheVision"));
            boolean armed = b.remaining("thaw") > 0 && b.data.getLong("thawKey") == expiry;
            l.row(armed ? "Confirm • give up vision" : "Thaw current vision",
                    "Clear your Frost preparation without refund. Confirm within 10s before preparing another.",
                    (armed ? "thawYes" : "thaw") + expiry, active, () -> {
                        if (armed) {
                            b.data.remove("stillHour"); b.data.remove("titheVision"); b.data.remove("thaw");
                        } else {
                            b.data.putLong("thaw", b.clock() + 200);
                            b.data.putLong("thawKey", expiry);
                        }
                    });
        }
        l.row("Trace Leonard’s tithe", "Frost lesson • packed ice + 500 power • interrupt one tithe within 10 min from inside the ring",
                "traceTithe", active && Lesson.RIME.learned(b) && vacant,
                () -> invoke(l, ball, Items.PACKED_ICE, 500, () -> {
                    b.data.putLong("titheVision", b.clock() + 12000);
                    l.mark("traceTithe");
                    return true;
                }));
        l.note("Tithe vision • " + b.remaining("titheVision") + "s", "At 75% health or lower, Leonard draws a blue ring. Leave it, use Rimeglass or stand inside it with a vision.");
        l.note("Rimeglass in the field", "Direct splash interrupts a skeleton drawing a bow. Hit early, then strike with a control spell or commanded host during the draw. Splash a Frozen Reliquary cache to buy 3s.");
        l.note("Frosted rim", "Sneak-use a drinkable Rimeglass brew on an empty boiling cauldron. Use a reagent twice to preview and add one. Tossing still takes stacks.");
        UrnArts.page(l, active, lessons);

        l.note("Rite of the Crystal Ball", "Medium ritual circle at night • 2,000 power • Quartz Sphere, gold ingot and Happenstance Oil.");
        l.note("Summon Leonard", "Cauldron • nether wart, Tear of the Goddess, Diamond Vapour, diamond, nether star. Finish with a Witch’s Hat. Allow 14,840 power without circles. Keep the column clear.");
        l.note("Witches’ brews • two capacity", "Start with nether wart. To invert, add fermented spider eye BEFORE the reagent. Add gunpowder for splash.");
        l.note("Amethyst shard • 300 power", "Seer’s Eye reveals foes and avoids briars. Invert for Gloaming. Crouch still to break nearby ordinary pursuit.");
        l.note("Honeycomb • 400 power", "Wax Seal catches one boss curse. Invert for Soul Choir to heal your familiar and up to five nearby bound undead.");
        l.note("Packed ice • 400 power", "Rimeglass slows and interrupts a tithe. Invert for Ash Mantle to shed flames and sprint.");
    }

    private static void invoke(Ledger l, CrystalBallBlockEntity ball, Item fee, int cost, BooleanSupplier action) {
        var level = l.p.serverLevel();
        if (ball == null || focus(l.b) != ball || !master(l.b) || !ball.ready(level.getGameTime())) {
            l.result = "Check your focus or let the glass recharge for five seconds.";
            return;
        }
        if (l.count(fee) < 1) {
            l.result = "Need one plain " + fee.getDescription().getString() + " in main inventory.";
            return;
        }
        var altar = AltarPower.nearest(level, ball.getBlockPos());
        if (altar == null || !altar.consumeFromCore(cost)) {
            l.result = "Need " + cost + " power at an altar in range.";
            return;
        }
        // Reserve the plain offering before spawning a guest. Forge listeners may cancel the spawn.
        if (!l.pay(fee, 1)) {
            altar.refundPower(cost);
            return;
        }
        if (!action.getAsBoolean()) {
            l.give(fee, 1);
            altar.refundPower(cost);
            l.result = "No change. Check the reading or clear a safe place for your guest.";
            return;
        }
        ball.readAt(level.getGameTime());
        WitcheryNetwork.sendCrystalBallReading(level, Vec3.atCenterOf(ball.getBlockPos()));
    }

    static boolean invite(Chronicle b) {
        var p = b.player;
        var level = p.serverLevel();
        if (level.getDifficulty() == Difficulty.PEACEFUL || b.remaining("inviteAfter") != 0
                || !level.getEntitiesOfClass(BabaYaga.class, p.getBoundingBox().inflate(24), m -> m.isOwnedBy(p)).isEmpty()) return false;
        var teacher = WitcheryEntities.BABA_YAGA.get().create(level);
        if (teacher == null) return false;
        for (var dir : Direction.Plane.HORIZONTAL) {
            for (int y : new int[] {0, 1, -1}) {
                var feet = p.blockPosition().relative(dir, 2).above(y);
                if (!level.hasChunkAt(feet) || level.isOutsideBuildHeight(feet.above()) || !level.getWorldBorder().isWithinBounds(feet)
                        || !p.mayInteract(level, feet) || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                        || !level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above())) continue;
                teacher.moveTo(feet.getX() + .5, feet.getY(), feet.getZ() + .5, dir.toYRot() + 180, 0);
                if (!level.noCollision(teacher) || !level.isUnobstructed(teacher)) continue;
                teacher.invite(p, b.character.key());
                if (!level.addFreshEntity(teacher)) return false;
                b.data.putLong("inviteAfter", b.clock() + 12000);
                FieldNotes.mark(b, "inviteBaba");
                WitcheryNetwork.sendPredictionArrival(level, teacher.position());
                b.notifyPlayer("Baba Yaga is here for 90s. Offer amethyst, honeycomb and packed ice by hand.");
                return true;
            }
        }
        return false;
    }

    public static void drank(ServerPlayer player) {
        var b = Chronicle.get(player, false);
        if (b != null && !DreamTravel.isSpiritWalking(player)) FieldNotes.mark(b, "drinkGlass");
    }

    public static boolean spendVision(ServerPlayer p) {
        var book = Chronicle.get(p, false);
        if (book == null || book.remaining("titheVision") == 0 || DreamTravel.isSpiritWalking(p)) return false;
        book.data.remove("titheVision");
        FieldNotes.mark(book, "breakTithe");
        book.notifyPlayer("You saw this tithe. The soul shield breaks for six seconds.");
        return true;
    }
}
