package art.arcane.witchery.item;

import art.arcane.witchery.brewing.BrewMixture;
import art.arcane.witchery.infusion.SymbolSpell;
import art.arcane.witchery.world.DreamTravel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import art.arcane.witchery.menu.LeonardsUrnMenu;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;

public final class LeonardsUrnItem extends Item {
    static final String TIER = "UrnTier";

    public LeonardsUrnItem() {
        super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
    }

    public static int tier(ItemStack stack) {
        var tag = stack.getTag();
        if (tag == null) return 0;
        return Mth.clamp(tag.contains(TIER, Tag.TAG_ANY_NUMERIC) ? tag.getInt(TIER) : tag.getInt("Damage"), 0, 3);
    }

    public static void setTier(ItemStack stack, int tier) {
        stack.getOrCreateTag().putInt(TIER, Mth.clamp(tier, 0, 3));
    }

    public static ItemStack upgrade(ItemStack urn, ItemStack extra) {
        var upgraded = urn.copy();
        int tier = tier(urn) + 1;
        setTier(upgraded, tier);
        ItemInventory.appendFirstSlot(upgraded, tier, extra);
        return upgraded;
    }

    public static NonNullList<ItemStack> contents(ItemStack stack) {
        return ItemInventory.load(stack, tier(stack) + 1);
    }

    public static void saveContents(ItemStack urn, List<ItemStack> contents) {
        ItemInventory.save(urn, contents);
    }

    public static BrewMixture splash(ItemStack stack) {
        if (!(stack.getItem() instanceof BrewBottleItem)) return null;
        BrewMixture mixture = BrewMixture.from(stack.getTag());
        return mixture != null && mixture.splash() ? mixture : null;
    }

    public static ItemStack active(Player player) {
        if (player.getMainHandItem().getItem() instanceof LeonardsUrnItem) return player.getMainHandItem();
        if (player.getOffhandItem().getItem() instanceof LeonardsUrnItem) return player.getOffhandItem();
        for (var stack : player.getInventory().items)
            if (stack.getItem() instanceof LeonardsUrnItem) return stack;
        return ItemStack.EMPTY;
    }

    public static int selected(ItemStack stack) {
        return stack.hasTag() ? Mth.clamp(stack.getTag().getInt("UrnWell"), 0, tier(stack)) : 0;
    }

    public static ItemStack readSpell(Player player, int slot) {
        var urn = active(player);
        if (urn.isEmpty() || slot < 0 || slot > tier(urn)) return ItemStack.EMPTY;
        return contents(urn).get(slot);
    }

    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flags) {
        lines.add(Component.literal("Well " + (selected(stack) + 1) + " of " + (tier(stack) + 1) + " • splash brews"));
        lines.add(Component.literal("Sneak-use • Mystic Branch in off hand"));
        lines.add(Component.literal("Disciplines • Field Grimoire on crystal ball"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack urn = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(urn);
        if (player.isShiftKeyDown() && player.getOffhandItem().getItem() instanceof MysticBranchItem) {
            if (player instanceof ServerPlayer server && !server.isSpectator() && !DreamTravel.isSpiritWalking(server)
                    && !server.getCooldowns().isOnCooldown(this)) {
                int well = selected(urn);
                SymbolSpell.urnSpell(well).cast(server.serverLevel(), server, 1, player.getOffhandItem());
                server.getCooldowns().addCooldown(this, 12);
            }
            return InteractionResultHolder.sidedSuccess(urn, level.isClientSide);
        }
        if (player instanceof ServerPlayer server) {
            int slot = player.getInventory().selected;
            NetworkHooks.openScreen(server, new SimpleMenuProvider(
                    (id, inventory, owner) -> new LeonardsUrnMenu(id, inventory, urn, slot), urn.getHoverName()),
                    buffer -> buffer.writeVarInt(tier(urn) + 1).writeVarInt(slot));
        }
        return InteractionResultHolder.sidedSuccess(urn, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) { return true; }
}
