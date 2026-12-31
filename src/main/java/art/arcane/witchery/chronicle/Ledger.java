package art.arcane.witchery.chronicle;

import art.arcane.witchery.network.WitcheryNetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;

/** Reconstruct the offered commands on the server, including their current prerequisites and costs.
 * The client only knows descriptions and opaque matching keys. No runnable survives a request. */
public final class Ledger {
    enum Section {
        INDEX("Field ledger"), ESTATE("Homestead"), COUNCIL("Coven"), CIRCLES("Ritual study"),
        HEXES("Poppets"), BOND("Familiar"), HOST("Undead host"), VAULT("Soul ledger"),
        ENVOYS("Factions"), OMENS("World events"), WEAVE("Living armour"), GARDEN("Apothecary"),
        BLOOD("Blood and moon"), PACT("Patrons"), REALMS("Expeditions"), FINALS("Legends"),
        GUIDE("Field notes"), SKY("Flight and glyphs"), GLASS("Glass and ash"), LOCAL("Local affairs"), OATHS("Greater paths"), MASTERY("Mastery journal");

        final String title;
        Section(String title) { this.title = title; }
    }
    public record Line(String label, String detail, String key) {}
    public record View(int section, String title, String profile, List<Line> lines, String result) {
        public boolean crystal() { return section == Section.GLASS.ordinal(); }
        public void write(FriendlyByteBuf out) {
            out.writeByte(section); out.writeUtf(title, 80).writeUtf(profile, 64).writeUtf(result, 200);
            out.writeVarInt(lines.size());
            for (var row : lines) out.writeUtf(row.label, 160).writeUtf(row.detail, 400).writeUtf(row.key, 192);
        }
        public static View read(FriendlyByteBuf in) {
            int section = in.readUnsignedByte();
            String title = in.readUtf(80), profile = in.readUtf(64), result = in.readUtf(200);
            int count = in.readVarInt();
            if (count < 0 || count > 256) throw new IllegalArgumentException("Invalid ledger size");
            var lines = new ArrayList<Line>();
            for (int i = 0; i < count; i++) lines.add(new Line(in.readUtf(160), in.readUtf(400), in.readUtf(192)));
            return new View(section, title, profile, lines, result);
        }
    }
    public record Request(int section, String profile, String action) {
        public void write(FriendlyByteBuf out) { out.writeByte(section); out.writeUtf(profile, 64).writeUtf(action, 192); }
        public static Request read(FriendlyByteBuf in) {
            return new Request(in.readUnsignedByte(), in.readUtf(64), in.readUtf(192));
        }
        public void handle(ServerPlayer player) {
            if (player == null || section < 0 || section >= Section.values().length
                    || !player.isHolding(stack -> stack.getItem() instanceof FieldGrimoire)) return;
            Chronicle book = Chronicle.get(player, false);
            if (book == null || !profile.isEmpty() && !profile.equals(book.character.key())) return;
            long now = book.clock();
            var transientData = player.getPersistentData();
            if (transientData.getLong("WitcheryLedgerTick") == now && now > 0) return;
            transientData.putLong("WitcheryLedgerTick", now);
            if (!action.isEmpty() && art.arcane.witchery.world.DreamTravel.isSpiritWalking(player)) {
                WitcheryNetwork.sendLedger(player, new View(section, Section.values()[section].title, book.character.key(),
                        List.of(new Line("Wake before working", "Items and ledger actions stay separate from spirit inventory.", "")), ""));
                return;
            }
            var page = new Ledger(book, Section.values()[section]);
            if (!action.isEmpty()) {
                if (profile.isEmpty()) return;
                if (book.data.getLong("ledgerWait") > book.clock()) {
                    page.result = "Wait a moment, then try again.";
                    WitcheryNetwork.sendLedger(player, page.view());
                    return;
                }
                book.data.putLong("ledgerWait", book.clock() + 3);
                String message = page.execute(action);
                page = new Ledger(book, page.section);
                page.result = message;
            }
            WitcheryNetwork.sendLedger(player, page.view());
        }
    }

    final Chronicle b;
    final Section section;
    final ServerPlayer p;
    final List<Line> rows = new ArrayList<>();
    final List<Runnable> commands = new ArrayList<>();
    String result = "";

    Ledger(Chronicle book, Section page) {
        b = book;
        p = book.player;
        section = page;
        switch (page) {
            case INDEX -> {
                for (var entry : Section.values()) if (entry != Section.INDEX)
                    rows.add(new Line(entry.title, summary(entry), "#" + entry.ordinal()));
            }
            case ESTATE, COUNCIL -> Homestead.page(this);
            case CIRCLES, HEXES, GARDEN -> Witchcraft.page(this);
            case BOND, HOST, VAULT -> Retinue.page(this);
            case ENVOYS, OMENS, REALMS, FINALS -> Adventures.page(this);
            case WEAVE, BLOOD, PACT -> Lineages.page(this);
            case GUIDE, MASTERY -> FieldNotes.page(this);
            case SKY -> Skycraft.page(this);
            case GLASS -> Divination.page(this);
            case LOCAL -> LocalAffairs.page(this);
            case OATHS -> {
                var o = new OathPlay(p,b.data);
                o.page((label,detail,key,ready,run) -> row(label,detail,key,ready,() -> {
                    run.run();
                    result=o.message;
                }));
            }
        }
    }

    static String summary(Section entry) {
        return switch (entry) {
            case ESTATE -> "Hearth, facilities, power and hobgoblins";
            case COUNCIL -> "Ranks, doctrines, duties and expeditions";
            case CIRCLES -> "Celestial research and circle modifiers";
            case HEXES -> "Stitch a monster hex into a poppet";
            case BOND -> "Training, charms and orders";
            case HOST -> "Promotions, command and formations";
            case VAULT -> "Group deployment and lost seals";
            case ENVOYS -> "Earn standing and exchange offerings";
            case OMENS -> "Investigate a local disturbance";
            case WEAVE -> "Grow a new lining in your chest armour";
            case GARDEN -> "Greenhouse harvests and brews";
            case BLOOD -> "Vampire houses and werewolf callings";
            case PACT -> "Contracts, debts and boons";
            case REALMS -> "Dream, Mirror and Torment challenges";
            case FINALS -> "Trials of mastery and legendary rewards";
            case MASTERY -> "Seven schools, trials and wand workings";
            case OATHS -> "Body, profession, workings and reversals";
            case LOCAL -> "Settlement, field and road commissions";
            case GLASS -> "Baba Yaga, crystal readings and Leonard’s urn";
            case SKY -> "Passengers, cargo, glyph memory and counterspells";
            default -> "Search goals and check earned seals";
        };
    }

    View view() { return new View(section.ordinal(), section.title, b.character.key(), rows, result); }

    void row(String label, String detail, String key, boolean ready, Runnable command) {
        rows.add(new Line(limit(label, 156), limit(detail, 396), ready && key.length() <= 192 ? key : ""));
        commands.add(ready ? command : null);
    }
    void note(String title, String detail) { row(title, detail, "", false, null); }
    static String limit(String text, int max) { return text.length() > max ? text.substring(0, max - 1) + "…" : text; }

    String execute(String key) {
        if (!key.isEmpty() && !key.startsWith("#")) {
            for (int i = 0; i < commands.size(); i++) {
                if (key.equals(rows.get(i).key) && commands.get(i) != null) {
                    commands.get(i).run();
                    return result.isEmpty() ? "Done" : limit(result, 196);
                }
            }
        }
        return "Conditions changed. Check the updated entry.";
    }

    int count(Item item) {
        int total = 0;
        for (var stack : p.getInventory().items) if (stack.is(item) && !stack.hasTag()) total += stack.getCount();
        return total;
    }

    boolean pay(Item item, int amount) {
        if (count(item) < amount) {
            result = "Need " + amount + " plain " + item.getDescription().getString() + " in main inventory";
            return false;
        }
        for (var stack : p.getInventory().items) {
            if (!stack.is(item) || stack.hasTag()) continue;
            int take = Math.min(amount, stack.getCount());
            stack.shrink(take);
            amount -= take;
            if (amount == 0) break;
        }
        p.getInventory().setChanged();
        return true;
    }
    void give(Item item, int amount) { ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(item, amount)); }
    void mark(String key) { FieldNotes.mark(b, key); }
}
