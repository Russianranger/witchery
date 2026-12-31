package art.arcane.witchery.chronicle;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static art.arcane.witchery.chronicle.NativeJournal.*;
import static art.arcane.witchery.chronicle.NativeWitchery.*;

/** Six-rank Forge 52 character choices. A path switch never resets the shared timers. */
final class NativeTalents {
    private NativeTalents() {}

    private static String key(ChronicleRules.Path path, int tier) {
        return switch (tier) {
            case 3 -> "branch_" + path.name();
            case 4 -> "kinship_" + path.name();
            case 5 -> "art_" + path.name();
            case 6 -> "living_" + path.name();
            default -> throw new IllegalArgumentException("Invalid choice rank");
        };
    }

    static int next(CompoundTag d, ChronicleRules.Path path) {
        for (int i = 3; i <= 6; i++) if (!d.contains(key(path, i))) return i;
        return 7;
    }
    static NativeBranch branch(CompoundTag d, ChronicleRules.Path path) {
        return NativeBranch.side(path, d.getBoolean(key(path, 3)));
    }
    private static NativeArt art(NativeBranch branch, boolean right) {
        return right ? branch.right : branch.left;
    }
    private static String label(CompoundTag d, ChronicleRules.Path path, int tier, boolean right) {
        return switch (tier) {
            case 3 -> {
                var b = NativeBranch.side(path, right);
                yield b.title + " • " + b.boon + " at the cost of " + b.cost;
            }
            case 4 -> right ? "Keeper’s Pact" : "Solitary Flame";
            case 5 -> art(branch(d, path), right).title;
            case 6 -> right ? "Living Art" : "Twin Art";
            default -> throw new IllegalArgumentException("Invalid choice rank");
        };
    }
    static void show(ServerPlayer p) {
        var d = book(p);
        var path = path(d);
        int rank = path.rank(d.getInt(path.name())), next = next(d, path);
        for (int i = 3; i < next && i <= rank; i++) tell(p, "Rank " + i + " • " + label(d, path, i, d.getBoolean(key(path, i))));
        if (rank >= next) {
            tell(p, "Hearth • feather for " + label(d, path, next, false) + " or flint for " + label(d, path, next, true));
            if (next == 4) tell(p, "Solitary extends the boon and cost. Keeper recovers faster near your bound pet and slower alone.");
            if (next == 5) tell(p, branch(d, path).left.text + " / " + branch(d, path).right.text);
            if (next == 6) tell(p, "Twin casts both techniques. Living repeats the selected technique on training every 30s.");
        }
    }
    static boolean choose(ServerPlayer p, ItemStack payment) {
        var d = book(p);
        var path = path(d);
        int tier = next(d, path);
        if (payment.is(Items.AMETHYST_SHARD)) {
            if (!p.isShiftKeyDown() || tier == 3) {
                tell(p, "Crouch with amethyst to undo only your most recent choice. No refund.");
                return false;
            }
            d.remove(key(path, tier - 1));
        } else {
            if (tier == 7 || path.rank(d.getInt(path.name())) < tier) {
                tell(p, tier == 7 ? "Mastered. Crouch with amethyst to undo your last choice." : "Reach rank " + tier + " first.");
                return false;
            }
            if (!payment.is(Items.FEATHER) && !payment.is(Items.FLINT)) return false;
            d.putBoolean(key(path, tier), payment.is(Items.FLINT));
        }
        payment.shrink(1);
        show(p);
        return true;
    }
    static int cast(ServerPlayer p, int rank) {
        var d = book(p);
        var path = path(d);
        int next = next(d, path);
        if (rank < 3 || next <= 3) return 0;
        var branch = branch(d, path);
        boolean vow = rank >= 4 && next > 4, keeper = vow && d.getBoolean(key(path, 4));
        buff(p, branch.benefit, vow && !keeper ? 400 : 240);
        buff(p, branch.drawback, vow && !keeper ? 200 : 120);
        if (rank >= 5 && next > 5) {
            boolean right = d.getBoolean(key(path, 5));
            art(branch, right).invoke(p);
            if (rank == 6 && next == 7 && !d.getBoolean(key(path, 6))) art(branch, !right).invoke(p);
        }
        return keeper ? (companion(p) != null ? -300 : 200) : 0;
    }
    static void training(ServerPlayer p, ChronicleRules.Path path, int rank) {
        var d = book(p);
        if (rank != 6 || next(d, path) != 7 || !d.getBoolean(key(path, 6)) || d.getLong("artAfter") > now(p)) return;
        var spell = art(branch(d, path), d.getBoolean(key(path, 5)));
        d.putLong("artAfter", now(p) + 600);
        spell.invoke(p);
        tell(p, "Living Art • " + spell.title);
    }
}
