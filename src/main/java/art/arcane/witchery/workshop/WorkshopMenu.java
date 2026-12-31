package art.arcane.witchery.workshop;

import art.arcane.witchery.registry.WitcheryMenus;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A temporary two-slot bench. Swaps return the old fitting to the input socket,
 * so neither a full backpack nor a second viewer can lose or duplicate a part. */
public final class WorkshopMenu extends AbstractContainerMenu {
    public final Fitting.Tool tool;
    private final ContainerLevelAccess access;
    private final SimpleContainer work = new SimpleContainer(2);

    public WorkshopMenu(int id, Inventory inventory, Fitting.Tool tool, ContainerLevelAccess access) {
        super(tool == Fitting.Tool.BROOM ? WitcheryMenus.BROOM_BENCH.get() : WitcheryMenus.WAND_TABLE.get(), id);
        this.tool = tool;
        this.access = access;
        for (int i = 0; i < 2; i++) {
            addSlot(new Slot(work, i, 20 + 48 * i, 46) {
                @Override public int getMaxStackSize() { return 1; }
                @Override public boolean mayPlace(ItemStack stack) {
                    return getContainerSlot() == 0 ? tool.accepts(stack)
                            : stack.getItem() instanceof WorkshopItem item && item.fits(tool) && !stack.hasTag();
                }
            });
        }
        for (int row = 0; row < 4; row++) {
            for (int x = 0; x < 9; x++) {
                addSlot(new Slot(inventory, row == 3 ? x : 9 + row * 9 + x, 44 + 18 * x, 134 + row * 18 + (row == 3 ? 4 : 0)));
            }
        }
    }

    public ItemStack equipment() { return work.getItem(0); }
    public ItemStack input() { return work.getItem(1); }

    public enum State { NEED_TOOL, EMPTY, WRONG_TIER, LOCKED, ALREADY_FITTED, UPGRADE, SWAP, FIT }

    // Twine opens one shared mount. A prism separates the two fittings.
    private Fitting.Socket occupied(Fitting.Socket socket) {
        if (tool == Fitting.Tool.WAND && Fitting.sockets(equipment()) == 2 && socket.row > 0
                && socket.on(equipment()) == null) return tool.socket(3 - socket.row);
        return socket;
    }

    public State state() {
        if (equipment().getCount() != 1 || !tool.accepts(equipment())) return State.NEED_TOOL;
        if (input().isEmpty()) return State.EMPTY;
        if (input().getCount() != 1 || !getSlot(1).mayPlace(input())) return State.WRONG_TIER;
        var item = (WorkshopItem) input().getItem();
        int count = Fitting.sockets(equipment());
        if (item.part == null) return item.capacity == count + 1 ? State.UPGRADE : State.WRONG_TIER;
        if (item.part.socket.row >= count && !(count == 2 && tool == Fitting.Tool.WAND)) return State.LOCKED;
        Fitting old = occupied(item.part.socket).on(equipment());
        return old == item.part ? State.ALREADY_FITTED : old == null ? State.FIT : State.SWAP;
    }

    public boolean enabled(int button) {
        if (button == 0) return switch (state()) {
            case FIT, SWAP, UPGRADE -> true;
            default -> false;
        };
        return button >= 1 && button <= 3 && input().isEmpty() && equipment().getCount() == 1
                && tool.socket(button - 1).on(equipment()) != null;
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (player.level().isClientSide || player.isSpectator() || !stillValid(player) || !enabled(button)) return false;
        var result = equipment().copy();
        Fitting old = null;
        if (button == 0 && state() == State.UPGRADE) {
            result.getOrCreateTagElement(Fitting.TAG).putInt("Sockets", Fitting.sockets(result) + 1);
        } else {
            var next = button == 0 ? ((WorkshopItem) input().getItem()).part : null;
            var socket = next != null ? next.socket : tool.socket(button - 1);
            var prior = occupied(socket);
            old = prior.on(result);
            if (prior != socket) prior.set(result, null);
            socket.set(result, next);
        }
        work.setItem(0, result);
        work.setItem(1, old == null ? ItemStack.EMPTY : new ItemStack(old.item()));
        access.execute((level, pos) -> level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.65F, 1.2F));
        broadcastChanges();
        return true;
    }

    @Override
    public boolean stillValid(Player player) { return stillValid(access, player, tool.station()); }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide) clearContainer(player, work);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack source = slot.getItem();
        ItemStack before = source.copy();
        if (index < 2) {
            if (!moveItemStackTo(source, 2, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            Slot target = getSlot(tool.accepts(source) ? 0 : 1);
            if (target.hasItem() || !target.mayPlace(source)) return ItemStack.EMPTY;
            target.setByPlayer(source.split(1));
        }
        if (source.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, source);
        return before;
    }
}
