package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.block.WitchCrop;
import art.arcane.witchery.config.WitcheryServerConfig;
import art.arcane.witchery.familiar.FamiliarBinding;
import art.arcane.witchery.integration.ExileCharacter;
import art.arcane.witchery.lycanthropy.Lycanthropy;
import art.arcane.witchery.vampirism.Vampirism;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import static art.arcane.witchery.chronicle.ChronicleRules.*;

/** Short-lived server view over a single character. No player references survive a callback. */
public final class Chronicle {
    private static final String ROOT = "WitcheryChronicleV1";
    final ServerPlayer player;
    final ExileCharacter character;
    final CompoundTag data;

    private Chronicle(ServerPlayer player, ExileCharacter character, CompoundTag data) {
        this.player = player;
        this.character = character;
        this.data = data;
    }

    @Nullable
    static Chronicle get(ServerPlayer player, boolean start) {
        if (!WitcheryServerConfig.CHRONICLE_ENABLED.get() || player instanceof FakePlayer
                || !player.isAlive() || player.isSpectator()) return null;
        CompoundTag root = player.getPersistentData();
        if (!start && !root.contains(Player.PERSISTED_NBT_TAG)) return null;
        CompoundTag persistent = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!start && !persistent.contains(ROOT)) return null;
        return open(player, ExileCharacter.current(player), start);
    }

    @Nullable
    static Chronicle open(ServerPlayer player, ExileCharacter character, boolean start) {
        if (!character.ready()) return null;
        CompoundTag root = player.getPersistentData();
        CompoundTag persistent = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag profiles = persistent.getCompound(ROOT);
        CompoundTag data = profiles.getCompound(character.key());
        if (!profiles.contains(character.key())) {
            if (!start) return null;
            data.putString("path", Path.HEDGE.name());
            profiles.put(character.key(), data);
            persistent.put(ROOT, profiles);
            root.put(Player.PERSISTED_NBT_TAG, persistent);
        }
        OathBook.migrate(data);
        var book = new Chronicle(player, character, data);
        if (!data.getBoolean("sixRanks")) Specializations.upgrade(book);
        return book;
    }

    // Death events fire when normal live-character access is unavailable.
    static void endOrdeal(ServerPlayer player) {
        var character = ExileCharacter.current(player);
        if (character.ready()) Adventures.clearTrial(player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound(ROOT).getCompound(character.key()));
    }

    public static void record(ServerPlayer player, Deed deed) {
        Chronicle book = get(player, false);
        if (book != null) book.add(deed);
    }

    long clock() { return player.server.overworld().getGameTime(); }
    long time() { return player.server.overworld().getDayTime(); }
    long day() { return Math.floorDiv(time(), 24000); }
    int count(Deed deed) { return data.getInt(deed.key()); }
    int training(Path path) { return data.getInt("study_" + path.name()); }
    int trust(String species) { return data.getInt("bond_" + species); }
    int stage() { return data.getInt("stage"); }

    Path active() {
        for (Path path : Path.values()) if (path.name().equals(data.getString("path"))) return path;
        return Path.HEDGE;
    }

    boolean available(Path path) {
        return path.available(character.level(), Vampirism.level(player), Lycanthropy.rank(player), count(Deed.DREAM) > 0);
    }

    void add(Deed deed) {
        if (deed == Deed.FEED) new OathPlay(player,data).fed();
        if (deed == Deed.DREAM) new OathPlay(player,data).woke();
        for (var other : Path.values()) if (other != active() && other.deed == deed && OathBook.physical(data,other)) train(other);
        if (deed == Deed.HUNT) Adventures.migrateTrial(this);
        if (deed == Deed.HERB) Threadcraft.harvest(this);
        data.putInt(deed.key(), Math.min(10000, count(deed) + 1));
        Path path = active();
        if (path.deed == deed && available(path)) {
            train(path);
            if (path == Path.VAMPIRE) PathPerks.fed(this);
            if (path == Path.WOLF) PathPerks.hunted(this);
        }
        if (deed == Deed.HERB || deed == Deed.HUNT || deed == Deed.RITE) {
            if (clock() >= data.getLong("bondAfter") && FamiliarBinding.nearby(player) != null) {
                String species = species();
                int before = trust(species);
                int next = Math.min(16, before + 1);
                data.putInt("bond_" + species, next);
                data.putLong("bondAfter", clock() + 200);
                if (before != next && next % 4 == 0) notifyPlayer("New familiar talent unlocked in your grimoire");
            }
        }
        Lineages.deed(this, deed);
        Adventures.deed(this, deed);
        FieldNotes.deed(this, deed);
        if (deed != Deed.NIGHT) progressNight(deed);
    }

    // Trades and minion kills train a study without fabricating campaign kills or nightly victories.
    void train(Path path) {
        if ((path != active() && !OathBook.physical(data,path)) || !available(path)) return;
        int before = training(path);
        int next = Math.min(path.threshold(MAX_RANK), before + 1);
        data.putInt("study_" + path.name(), next);
        if (path.rank(next) > path.rank(before)) {
            int rank = path.rank(next);
            if (rank==2) new OathPlay(player,data).teach(path);
            notifyPlayer(path.title + " reached rank " + rank + (rank == 2 ? " • " + path.practice()
                    : " • Talents and Ledger → Greater paths"));
        }
        if (path == active() && path.rank(next) == MAX_RANK) Specializations.onTraining(this);
    }

    String species() {
        var type = FamiliarBinding.activeType(player);
        return type == null ? "" : type.name();
    }

    boolean watching() {
        return WitcheryServerConfig.CHRONICLE_NIGHTS.get() && data.getBoolean("watch");
    }

    void toggleWatch() {
        data.putBoolean("watch", !watching());
        if (watching()) startNight();
        else data.putBoolean("patrols", false);
    }

    boolean resolved() {
        return data.contains("lastVictory") && day() <= data.getLong("lastVictory");
    }

    int progress() { return data.getLong("eventDay") == day() ? data.getInt("score") : 0; }

    boolean openNight() {
        return watching() && (player.level().dimension() == Level.OVERWORLD || player.level().dimension() == Level.NETHER)
                && canEnter(time(), data.contains("lastVictory") ? data.getLong("lastVictory") : Long.MIN_VALUE);
    }

    void nightTick() {
        Encounters.tick(this);
        if (openNight()) {
            startNight();
            Gifts.omen(player, Moon.on(day()), progress());
        }
    }

    private void startNight() {
        if (!openNight()) return;
        Moon moon = Moon.on(day());
        if (!data.contains("eventDay") || day() != data.getLong("eventDay")) {
            data.putLong("eventDay", day());
            data.putInt("score", 0);
            notifyPlayer(moon.title + " • " + moon.task + " (" + moon.goal + ") before dawn");
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.65F, 0.8F);
        }
    }

    private void progressNight(Deed deed) {
        if (!openNight()) return;
        Moon moon = Moon.on(day());
        if (moon.deed != deed) return;
        startNight();
        int next = progress() + 1;
        data.putLong("eventDay", day());
        data.putInt("score", next);
        if (next < moon.goal) {
            player.displayClientMessage(Component.literal(moon.title + "  " + next + " / " + moon.goal), true);
            return;
        }
        data.putLong("lastVictory", day());
        add(Deed.NIGHT);
        WitchCrop seed = switch (moon) {
            case BLOOD -> WitchCrop.GARLIC;
            case PACK -> WitchCrop.WOLFSBANE;
            case BLIGHT -> WitchCrop.MANDRAKE;
            case TRIAL -> WitchCrop.BELLADONNA;
            case RIFT -> WitchCrop.GARLIC;
            case GHOSTS -> WitchCrop.SNOWBELL;
            case COVEN -> WitchCrop.ARTICHOKE;
            case HARVEST -> WitchCrop.BELLADONNA;
        };
        var reward = new ItemStack(seed.seed(), 2);
        notifyPlayer(moon.title + " complete • " + reward.getHoverName().getString() + " ×2");
        player.getInventory().placeItemBackInInventory(reward);
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 1.2F);
    }

    boolean canSeal(Chapter chapter) {
        boolean nights = WitcheryServerConfig.CHRONICLE_NIGHTS.get();
        return stage() == chapter.ordinal() && character.level() >= chapter.level
                && count(chapter.objective(nights)) >= chapter.required(nights);
    }

    void seal(Chapter chapter) {
        if (!canSeal(chapter)) return;
        data.putInt("stage", stage() + 1);
        award(chapter.name().toLowerCase(java.util.Locale.ROOT));
        player.playNotifySound(SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.7F, 1);
        notifyPlayer("Chapter sealed • " + chapter.title);
    }

    void award(String name) {
        var advancement = player.server.getAdvancements().getAdvancement(
                ResourceLocation.fromNamespaceAndPath(Witchery.MODID, "chronicle/" + name));
        if (advancement != null && !player.getAdvancements().getOrStartProgress(advancement).isDone()) {
            player.getAdvancements().award(advancement, "sealed");
        }
    }

    int remaining(String key) {
        return (int) Math.max(0, (data.getLong(key) - clock() + 19) / 20);
    }

    boolean chooseOrCast(Path path) {
        if (!available(path)) return false;
        if (active() != path) {
            data.putString("path", path.name());
            return false;
        }
        if (remaining("pathAfter") > 0) return false;
        int rank = path.rank(training(path));
        data.putLong("pathAfter", clock() + cooldown(rank, stage()) + Specializations.recovery(this));
        Gifts.cast(player, path, rank);
        if (path == Path.NECROMANCER) GraveHost.rally(this);
        Specializations.apply(this);
        Regalia.onGift(this);
        return true;
    }

    boolean use(Gift gift) {
        String species = species();
        int trust = trust(species);
        var pet = FamiliarBinding.nearby(player);
        if (pet == null || !gift.usable(species, trust) || remaining("petAfter") > 0) return false;
        int rank = bondRank(trust);
        data.putLong("petAfter", clock() + cooldown(rank, stage()));
        Gifts.assist(player, pet, gift, rank);
        return true;
    }

    void observe() {
        if (FamiliarBinding.nearby(player) != null) {
            data.putInt(Deed.BIND.key(), 1);
            FieldNotes.deed(this, Deed.BIND);
        }
        if (player.level().dimension() == Level.END) data.putInt(Deed.END.key(), 1);
    }

    void notifyPlayer(String text) {
        player.sendSystemMessage(Component.literal("§6✦ §r" + text));
    }
}
