package art.arcane.witchery.chronicle;

import art.arcane.witchery.block.CoffinBlock;
import art.arcane.witchery.block.WolfAltarBlock;
import art.arcane.witchery.capability.WitcheryPlayerDataProvider;
import art.arcane.witchery.lycanthropy.Lycanthropy;
import art.arcane.witchery.vampirism.Vampirism;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.Items;

import static art.arcane.witchery.chronicle.ChronicleRules.Path.*;
import static art.arcane.witchery.chronicle.PathPerks.give;
import static net.minecraft.world.effect.MobEffects.*;

/** Small, local extensions to the existing coffin, pack altar and patron contracts. */
public final class Sanctum {
    private Sanctum() {}
    static final int MAX_BLOOD = 2000;

    public static void taste(ServerPlayer player, int gained) {
        var b = Chronicle.get(player, false);
        if (b == null || gained <= 0 || !b.available(VAMPIRE) || b.active() != VAMPIRE) return;
        b.data.putInt("vintage", gained >= 250 ? 3 : gained >= 100 ? 2 : 1);
    }
    private static BlockPos nearby(Chronicle b, boolean wolf) {
        var p = b.player;
        var level = p.serverLevel();
        for (var pos : BlockPos.withinManhattan(p.blockPosition(), 3, 2, 3)) {
            if (!pos.closerToCenterThan(p.position(), 4) || !level.hasChunkAt(pos)) continue;
            var block = level.getBlockState(pos).getBlock();
            if ((wolf ? block instanceof WolfAltarBlock : block instanceof CoffinBlock) && level.mayInteract(p, pos))
                return pos.immutable();
        }
        return null;
    }

    static void page(Ledger l) {
        var b = l.b;
        var p = l.p;
        var d = b.data;
        if (b.active() == VAMPIRE && b.available(VAMPIRE)) {
            var coffin = nearby(b, false);
            var blood = WitcheryPlayerDataProvider.get(p).resolve().orElse(null);
            if (blood == null) return;
            int reserve = Math.max(0, Math.min(MAX_BLOOD, d.getInt("coffinReserve")));
            int quality = d.getInt("vintage");
            int available = blood.getBloodPower();
            int amount = Math.min(250, Math.min(available, MAX_BLOOD - reserve));
            int restore = Math.min(250, Math.min(blood.getMaxBloodPower() - available, reserve));
            l.note("Coffin • " + reserve + " / " + MAX_BLOOD + " banked", "Blood " + available + " • vintage " + quality
                    + "/3. A feed of 100 or 250 grants quality 2 or 3. Transfers do not count as feeds.");
            l.row("Bank " + amount + " blood", "Stand beside a coffin to move up to 250 blood into your character's reserve.",
                    "bank" + reserve + "_" + amount, coffin != null && amount > 0 && !p.isCreative(), () -> {
                        if (Vampirism.drawBlood(p, amount)) d.putInt("coffinReserve", reserve + amount);
                    });
            l.row("Withdraw " + restore + " blood", "Coffin • the reserve stays with this character and cannot overfill your blood pool.",
                    "withdraw" + reserve + "_" + restore, coffin != null && restore > 0 && !p.isCreative(), () -> {
                        if (Vampirism.restoreStored(p, restore)) d.putInt("coffinReserve", reserve - restore);
                    });
            l.row("Drink the vintage", "Coffin • 100 banked blood • gain night vision for 30s per quality and regeneration at quality 3.",
                    "vintage" + quality + reserve, coffin != null && reserve >= 100 && quality > 0 && b.remaining("vintageWait") == 0,
                    () -> {
                        d.putInt("coffinReserve", reserve - 100);
                        d.remove("vintage");
                        d.putLong("vintageWait", b.clock() + 1200);
                        give(p, NIGHT_VISION, 30 * quality);
                        if (quality >= 3) give(p, REGENERATION, 8);
                    });
        } else if (b.active() == WOLF && b.available(WOLF)) {
            var altar = nearby(b, true);
            int rank = d.getInt("denRank");
            int price = 4 << Math.min(rank, 3);
            l.note("Den " + rank + "/3 • " + (inside(b) ? "inside" : "outside"),
                    "Hunt while shifted near the linked Wolf Altar to rally your own wolves and gain an extra rage. Radius " + (12 + 8 * rank));
            l.row("Mark a den", "Stand beside a Wolf Altar and pay four bones. Replaces your previous territory and resets its rank.",
                    "den" + altar, altar != null && (!d.contains("den") || d.getLong("den") != altar.asLong()
                            || !Homestead.dimension(b).equals(d.getString("denDim"))), () -> {
                        if (!l.pay(Items.BONE, 4)) return;
                        d.putLong("den", altar.asLong());
                        d.putString("denDim", Homestead.dimension(b));
                        d.putInt("denRank", 1);
                    });
            l.row("Enlarge territory", "Spend " + price + " bones and three rage at the marked Wolf Altar. Adds 8 blocks of range.",
                    "denRank" + rank, rank > 0 && rank < 3 && inside(b) && altar != null
                            && altar.asLong() == d.getLong("den") && d.getInt("rage") >= 3, () -> {
                        if (!l.pay(Items.BONE, price)) return;
                        d.putInt("rage", d.getInt("rage") - 3);
                        d.putInt("denRank", rank + 1);
                    });
        } else l.note("Coffins and dens", "Choose an available Vampire or Werewolf path to manage blood reserves or mark territory.");
    }
    static boolean inside(Chronicle b) {
        var d = b.data;
        if (!d.contains("den") || !Homestead.dimension(b).equals(d.getString("denDim"))) return false;
        var pos = BlockPos.of(d.getLong("den"));
        var level = b.player.serverLevel();
        return pos.closerToCenterThan(b.player.position(), 12 + 8 * Math.min(3, d.getInt("denRank")))
                && level.hasChunkAt(pos) && level.getBlockState(pos).getBlock() instanceof WolfAltarBlock;
    }
    static void hunt(Chronicle b) {
        if (!Lycanthropy.isShifted(b.player) || !inside(b) || b.remaining("denWait") > 0) return;
        b.data.putLong("denWait", b.clock() + 200);
        b.data.putInt("rage", Math.min(5, b.data.getInt("rage") + 1));
        int rank = Math.min(3, b.data.getInt("denRank"));
        var p = b.player;
        for (var wolf : p.level().getEntitiesOfClass(Wolf.class, p.getBoundingBox().inflate(12),
                w -> w.isOwnedBy(p) && w.isAlive() && !w.isOrderedToSit())) {
            OracleBrew.restore(wolf, rank);
            give(wolf, MOVEMENT_SPEED, 4 * rank);
        }
    }

    static void terms(Ledger l, String name, boolean active) {
        if (name.isEmpty()) return;
        var b = l.b;
        var d = b.data;
        int paid = d.getInt("honour" + name);
        String state = d.getString("terms" + name);
        boolean renegotiate = active && Homestead.linked(b, EstateStation.Kind.BINDING_CHAMBER)
                && paid >= 3 && d.getInt("debt") == 0 && b.remaining("pactEnd") == 0;
        l.note("Terms • " + (state.isEmpty() ? "Ordinary" : state) + " • " + paid + " paid",
                "After 3 payments, clear all debt and return to the Binding Chamber with one emerald to renegotiate.");
        for (String term : new String[]{"Loyal", "Subjugate", "Ordinary"}) {
            String use = switch (term) {
                case "Loyal" -> "Gain one Infernal standing on repayment. Longer 90s wait.";
                case "Subjugate" -> "Invoke every 30s but owe twice the normal debt.";
                default -> "One debt and a 60s wait.";
            };
            l.row(term, use, "terms" + name + term, renegotiate && !term.equals(state), () -> {
                if (l.pay(Items.EMERALD, 1)) d.putString("terms" + name, term);
            });
        }
    }
}
