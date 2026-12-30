package art.arcane.witchery.chronicle;

import art.arcane.witchery.config.WitcheryServerConfig;
import art.arcane.witchery.familiar.FamiliarBinding;
import art.arcane.witchery.network.WitcheryNetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

import static art.arcane.witchery.chronicle.ChronicleRules.*;

public final class FieldGrimoire extends Item {
    public FieldGrimoire() { super(new Properties().stacksTo(1).rarity(Rarity.UNCOMMON)); }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> text, TooltipFlag flags) {
        text.add(Component.literal("Use to study • Sneak and use to cast"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer reader) {
            Chronicle book = Chronicle.get(reader, true);
            if (book == null) {
                reader.displayClientMessage(Component.literal(WitcheryServerConfig.CHRONICLE_ENABLED.get()
                        ? "Grimoire paused until your RPG character is ready." : "Grimoires are disabled on this server."), true);
            } else {
                book.observe();
                if (!reader.isShiftKeyDown() || !book.chooseOrCast(book.active())) {
                    WitcheryNetwork.sendGrimoire(reader, page(book, 0, book.active().ordinal(), true));
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    public record Page(int tab, int index, int total, String profile, String title, String status, String text,
                       String action, int progress, int goal, boolean enabled, boolean open) {
        public void write(FriendlyByteBuf out) {
            out.writeByte(tab).writeByte(index).writeByte(total);
            for (String line : List.of(profile, title, status, text, action)) out.writeUtf(line, 512);
            out.writeVarInt(progress).writeVarInt(goal).writeBoolean(enabled).writeBoolean(open);
        }
        public static Page read(FriendlyByteBuf buf) {
            return new Page(buf.readUnsignedByte(), buf.readUnsignedByte(), buf.readUnsignedByte(),
                    buf.readUtf(512), buf.readUtf(512), buf.readUtf(512), buf.readUtf(512), buf.readUtf(512),
                    buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean());
        }
    }

    /** Require the exact action the client saw, even if it changed character or double clicked. */
    public record Request(int tab, int index, String profile, String action) {
        public void write(FriendlyByteBuf out) {
            out.writeByte(tab).writeByte(index);
            out.writeUtf(profile, 64).writeUtf(action, 64);
        }
        public static Request read(FriendlyByteBuf buf) {
            return new Request(buf.readUnsignedByte(), buf.readUnsignedByte(), buf.readUtf(64), buf.readUtf(64));
        }

        public void handle(ServerPlayer player) {
            if (player == null || !player.isHolding(stack -> stack.getItem() instanceof FieldGrimoire)
                    || tab < 0 || tab > 5 || index < 0 || index >= size(tab)) return;
            var book = Chronicle.get(player, false);
            if (book == null) return;
            book.observe();
            Page current = page(book, tab, index);
            if (!action.isEmpty() && current.enabled() && current.action().equals(action) && current.profile().equals(profile)) {
                switch (tab) {
                    case 0 -> book.chooseOrCast(Path.values()[index]);
                    case 1 -> book.use(Gift.values()[index]);
                    case 2 -> Encounters.act(book, index);
                    case 3 -> book.seal(Chapter.values()[index]);
                    case 4 -> Specializations.select(book, index);
                }
                current = page(book, tab, index);
            }
            WitcheryNetwork.sendGrimoire(player, current);
        }
    }

    private static int size(int tab) {
        return switch (tab) {
            case 0 -> Path.values().length;
            case 1 -> Gift.values().length;
            case 2 -> 2 + Faction.values().length;
            case 3 -> Chapter.values().length;
            case 4 -> 5;
            default -> Faction.values().length;
        };
    }

    static Page page(Chronicle book, int tab, int index) {
        return page(book, tab, index, false);
    }

    private static Page page(Chronicle book, int tab, int index, boolean open) {
        String profile = book.character.inPack() ? "RPG " + book.character.key().substring(5) + " • Lv " + book.character.level()
                : "Standalone";
        boolean pack = book.character.inPack();
        switch (tab) {
            case 0 -> {
                Path path = Path.values()[index];
                int xp = book.training(path), rank = path.rank(xp);
                int wait = book.remaining("pathAfter");
                boolean chosen = book.active() == path;
                boolean allowed = book.available(path);
                String action = !allowed ? "Locked" : !chosen ? "Study this path"
                        : wait > 0 ? "Recovering • " + wait + "s" : "Cast gift";
                String need = book.character.level() < path.level ? "Requires RPG level " + path.level
                        : path == Path.DREAMER ? "Wake from the Dream first" : "Requires this transformation";
                return new Page(tab, index, size(tab), profile, path.title,
                        !allowed ? need : (chosen ? "Studying" : "Available") + " • Rank " + rank + " / 3",
                        path.gift + "\n" + (rank == 3 ? "Mastered" : path.task + " while studying.")
                                + (pack ? "\nOpens at level " + path.level + "." : ""), action, xp,
                        path.target(rank), allowed && (!chosen || wait == 0), open);
            }
            case 1 -> {
                Gift gift = Gift.values()[index];
                String species = book.species();
                int xp = book.trust(species), wait = book.remaining("petAfter");
                boolean near = FamiliarBinding.nearby(book.player) != null;
                boolean ready = gift.usable(species, xp) && near;
                String action = !near ? "Call your familiar" : !ready ?
                        (gift.bond == 0 ? "Needs " + gift.title : "Bond " + gift.bond + " needed")
                        : wait > 0 ? "Resting • " + wait + "s" : "Ask for help";
                return new Page(tab, index, size(tab), profile, gift.title + (gift.bond > 0 && !gift.name().equals(species) ? " aspect" : ""),
                        near ? species + " • Bond rank " + bondRank(xp) : "No familiar within 16 blocks",
                        gift.description + "\nHunt, harvest witch crops or finish rites together. One bond point per 10s.",
                        action, xp, 16, ready && wait == 0, open);
            }
            case 2 -> {
                if (index > 0) return Encounters.page(book, index, profile);
                boolean tomorrow = Math.floorMod(book.time(), 24000) >= 23000;
                Moon moon = Moon.on(book.day() + (tomorrow ? 1 : 0));
                boolean enabled = WitcheryServerConfig.CHRONICLE_NIGHTS.get();
                String status = !enabled ? "Disabled on this server" : !tomorrow && book.resolved()
                        ? "Completed" : book.openNight() ? "Active until dawn" : "Next challenge";
                return new Page(tab, 0, size(tab), profile, moon.title, status,
                        moon.task + " (" + moon.goal + "). " + moon.omen
                                + "\nWatch in the Overworld or Nether before dawn. Win two seeds and chapter credit.",
                        book.watching() ? "Stop watching" : "Watch each night",
                        tomorrow ? 0 : book.progress(), moon.goal, enabled, open);
            }
            case 5 -> {
                var faction = Faction.values()[index];
                int pieces = Regalia.count(book.player, faction);
                var focus = faction.focus().getDescription().getString();
                String status = faction.champion + " • " + faction.seals + " seals" + (pack ? " • Lv " + faction.level : "");
                return new Page(tab, index, size(tab), profile, focus, status, RelicFocus.skill(faction)
                        + "\nCraft leather armor with gold and a " + faction.title + " Sigil. Two pieces grant "
                        + Regalia.blessing(faction).toLowerCase(java.util.Locale.ROOT)
                        + " on a path cast. Four boost this focus by 25% and save 3s.", pieces + " / 4 worn",
                        pieces, 4, false, open);
            }
            case 4 -> { return Specializations.page(book, index, profile); }
            default -> {
                Chapter chapter = Chapter.values()[index];
                boolean sealed = book.stage() > index;
                boolean nights = WitcheryServerConfig.CHRONICLE_NIGHTS.get();
                int required = chapter.required(nights);
                String status = sealed ? "Sealed" : index > book.stage() ? "Seal the previous chapter first"
                        : book.character.level() < chapter.level ? "Requires RPG level " + chapter.level : "Current chapter";
                return new Page(tab, index, size(tab), profile, chapter.title, status,
                        chapter.instructions(nights) + (pack ? "\nOpens at level " + chapter.level + "." : ""),
                        sealed ? "Complete" : "Seal chapter", Math.min(required, book.count(chapter.objective(nights))),
                        required, book.canSeal(chapter), open);
            }
        }
    }
}
