package art.arcane.witchery.integration;

import art.arcane.witchery.config.WitcheryCommonConfig;
import art.arcane.witchery.Witchery;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandlerModifiable;
import top.theillusivec4.curios.api.CuriosApi;

public final class CuriosCompat {
    private static final TagKey<Item> VAMPIRE_MORTALITY_ACCESSORIES = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Witchery.MODID, "vampire_mortality_accessories"));

    private static final TagKey<Item> DREAM_BACKPACKS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Witchery.MODID, "dream_backpacks"));
    private static final String SLOT = "WitcheryCurioSlot";
    private static final String INDEX = "WitcheryCurioIndex";
    private static final String COSMETIC = "WitcheryCosmetic";

    private CuriosCompat() {}

    private static boolean enabled() {
        return ModList.get().isLoaded("curios") && WitcheryCommonConfig.ALLOW_MOD_INTEGRATION.get();
    }

    public static boolean disablesVampireProtection(ServerPlayer player) {
        return enabled() && Hooks.hasMortalityAccessory(player);
    }

    /** Called only after successful travel. Keep physical and Dream storage in separate recovery lists. */
    public static void parkBackpacks(ServerPlayer player, CompoundTag session, String key) {
        if (!enabled()) return;
        ListTag pending = session.getList(key, Tag.TAG_COMPOUND);
        Hooks.park(player, pending);
        if (!pending.isEmpty()) session.put(key, pending);
    }

    public static boolean restoreBackpack(ServerPlayer player, CompoundTag record, ItemStack stack) {
        return record.contains(SLOT, Tag.TAG_STRING) && enabled() && stack.is(DREAM_BACKPACKS)
                && Hooks.restore(player, record, stack);
    }

    private static final class Hooks {
        static void park(ServerPlayer player, ListTag pending) {
            CuriosApi.getCuriosInventory(player).ifPresent(inventory ->
                    inventory.getCurios().forEach((name, slots) -> {
                        parkSlots(name, false, slots.getStacks(), pending);
                        parkSlots(name, true, slots.getCosmeticStacks(), pending);
                    }));
        }

        private static void parkSlots(String name, boolean cosmetic, IItemHandlerModifiable slots, ListTag pending) {
            for (int index = 0; index < slots.getSlots(); index++) {
                ItemStack stack = slots.getStackInSlot(index);
                if (stack.isEmpty() || !stack.is(DREAM_BACKPACKS)) continue;
                CompoundTag record = stack.save(new CompoundTag());
                record.putString(SLOT, name);
                record.putInt(INDEX, index);
                record.putBoolean(COSMETIC, cosmetic);
                // 255 is outside the vanilla slot ranges. Recovery can use any free inventory space.
                record.putByte("Slot", (byte) -1);
                slots.setStackInSlot(index, ItemStack.EMPTY);
                pending.add(record);
            }
        }

        static boolean restore(ServerPlayer player, CompoundTag record, ItemStack stack) {
            return CuriosApi.getCuriosInventory(player).map(inventory ->
                    inventory.getStacksHandler(record.getString(SLOT)).map(group -> {
                        var slots = record.getBoolean(COSMETIC) ? group.getCosmeticStacks() : group.getStacks();
                        int index = record.getInt(INDEX);
                        if (index < 0 || index >= slots.getSlots() || !slots.getStackInSlot(index).isEmpty()
                                || !slots.isItemValid(index, stack) || stack.getCount() > slots.getSlotLimit(index)) return false;
                        slots.setStackInSlot(index, stack);
                        return true;
                    }).orElse(false)).orElse(false);
        }

        static boolean hasMortalityAccessory(ServerPlayer player) {
            return CuriosApi.getCuriosInventory(player).map(inventory -> inventory.findFirstCurio(
                    stack -> stack.is(VAMPIRE_MORTALITY_ACCESSORIES)).isPresent()).orElse(false);
        }
    }
}
