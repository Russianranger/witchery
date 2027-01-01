package art.arcane.witchery.chronicle;

import art.arcane.witchery.config.WitcheryServerConfig;
import art.arcane.witchery.entity.Reflection;
import art.arcane.witchery.integration.ExileBosses;
import art.arcane.witchery.registry.WitcheryEntities;
import art.arcane.witchery.registry.WitcheryItems;
import art.arcane.witchery.world.MirrorTravel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A spent chart changes one fight, never the dimension, the linked portal or the original Reflection. */
public final class MirrorChart extends Item {
    enum Affix {
        HASTE("Fleet", "30% faster pursuit"),
        ARMOR("Silvered", "+8 armor"),
        LEECH("Thirsting", "Heals 5 on a melee hit"),
        FROST("Rimed", "Melee chills for 3s"),
        RUPTURE("Fractured", "Leave the violet ring before it bursts");

        final String title, text;
        Affix(String title, String text) { this.title = title; this.text = text; }
        int bit() { return 1 << ordinal(); }
    }

    private static final String KEY = "MirrorAffixes";
    private final int tier;
    public MirrorChart(int tier) {
        super(new Properties().stacksTo(1).rarity(tier == 3 ? Rarity.EPIC : Rarity.RARE));
        this.tier = tier;
    }

    static Faction faction(int tier) { return Faction.values()[tier - 1]; }
    static int gate(int tier) { return tier == 1 ? 65 : tier == 2 ? 75 : 80; }
    static int shards(int tier) { return 1 << tier; }

    static int roll(int tier, RandomSource random, int previous) {
        int mask;
        do {
            mask = 0;
            while (Integer.bitCount(mask) < tier) mask |= 1 << random.nextInt(Affix.values().length);
        } while (mask == previous);
        return mask;
    }

    static int valid(int tier, int mask) {
        int clean = mask & ((1 << Affix.values().length) - 1);
        return Integer.bitCount(clean) == tier ? clean : (1 << tier) - 1;
    }

    int affixes(ItemStack chart) {
        return valid(tier, chart.hasTag() ? chart.getTag().getInt(KEY) : 0);
    }

    @Override public void onCraftedBy(ItemStack chart, Level level, Player player) {
        super.onCraftedBy(chart, level, player);
        if (!level.isClientSide) chart.getOrCreateTag().putInt(KEY, roll(tier, level.random, 0));
    }

    @Override public void appendHoverText(ItemStack chart, @Nullable Level level, List<Component> lines, TooltipFlag flags) {
        lines.add(Component.literal("Tier " + tier + " • " + faction(tier).champion + " • 5 min"));
        for (var a : Affix.values()) if ((affixes(chart) & a.bit()) != 0)
            lines.add(Component.literal(a.title + " • " + a.text));
        lines.add(Component.literal("Use in a cleared mirror room • " + shards(tier) + " shards"));
        lines.add(Component.literal("Sneak-use to reroll for 1 Lucid Thread"));
    }

    static boolean enabled(ServerPlayer owner) {
        return WitcheryServerConfig.CHRONICLE_ENCOUNTERS.get() && !owner.isCreative() && !owner.isSpectator()
                && owner.isAlive() && owner.level().getDifficulty() != Difficulty.PEACEFUL
                && owner.level().getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        var item = user.getItemInHand(hand);
        if (!(user instanceof ServerPlayer player)) return InteractionResultHolder.success(item);
        if (user.isShiftKeyDown()) {
            if (!spend(player, WitcheryItems.LUCID_THREAD.get())) return fail(player, item, "Rerolling costs one Lucid Thread.");
            item.getOrCreateTag().putInt(KEY, roll(tier, level.random, affixes(item)));
            player.getCooldowns().addCooldown(this, 10);
            player.displayClientMessage(Component.literal("Chart redrawn. Inspect the new affixes."), true);
            return InteractionResultHolder.consume(item);
        }
        var book = Chronicle.get(player, false);
        if (book == null) return fail(player, item, "Open your Field Grimoire first.");
        if (!enabled(player)) return fail(player, item, "Requires survival, hostile encounters and mob spawning.");
        if (book.character.level() < gate(tier)) return fail(player, item, "Requires RPG level " + gate(tier) + ".");
        var room = MirrorTravel.clearedRoom(player);
        if (room == null) return fail(player, item, "Defeat the Reflection and stand inside its mirror room.");
        if (!deploy(book, room, tier, affixes(item))) return fail(player, item, "Clear the middle of the room and finish any active trial.");
        item.shrink(1);
        book.notifyPlayer("Mirror trial " + tier + " • Five minutes. Stay in this room to claim the spoils.");
        return InteractionResultHolder.consume(item);
    }

    static boolean spend(ServerPlayer player, Item material) {
        if (player.isSpectator()) return false;
        if (player.isCreative()) return true;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            var stack = inventory.getItem(i);
            if (!stack.isEmpty() && stack.is(material)) {
                stack.shrink(1);
                inventory.setChanged();
                return true;
            }
        }
        return false;
    }

    static InteractionResultHolder<ItemStack> fail(Player player, ItemStack item, String text) {
        player.displayClientMessage(Component.literal(text), true);
        return InteractionResultHolder.fail(item);
    }

    static boolean deploy(Chronicle book, BlockPos room, int tier, int mask) {
        return deploy(book, room, tier, mask, -1);
    }

    static boolean deploy(Chronicle book, BlockPos room, int tier, int mask, int theme) {
        var level = book.player.serverLevel();
        if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(room))) return false;
        var bounds = Reflection.roomBounds(room);
        if (!level.getEntitiesOfClass(NightAdversary.class, bounds, LivingEntity::isAlive).isEmpty()
                || !level.getEntitiesOfClass(Reflection.class, bounds, LivingEntity::isAlive).isEmpty()) return false;
        var boss = WitcheryEntities.NIGHT_ADVERSARY.get().create(level);
        if (boss == null) return false;
        boss.moveTo(room.getX() + 4.5, room.getY() - 1.9, room.getZ() + 0.5, 90, 0);
        if (!level.noCollision(boss) || !level.getEntitiesOfClass(LivingEntity.class, boss.getBoundingBox()).isEmpty()) return false;
        var oath = new OathPlay(book.player,book.data);
        int adjusted = oath.mask(mask);
        boss.trial(book, room, tier, mask);
        if (adjusted != mask) boss.alter(adjusted);
        boss.theme = theme;
        Beyond.prepare(book, boss, theme);
        if (!level.addFreshEntity(boss)) return false;
        ExileBosses.match(boss, book.player, gate(tier));
        oath.entered(mask,adjusted);
        return true;
    }
}
