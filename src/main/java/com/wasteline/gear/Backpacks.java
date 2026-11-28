package com.wasteline.gear;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.registry.WastelineDataMaps.Clothing;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.items.IItemHandler;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * Backpacks hold items in their {@code minecraft:container} component. A backpack opens
 * only while worn in the Curios "back" slot (press the backpack key), so the open bag
 * can never be moved into itself or swapped out mid-use.
 */
public final class Backpacks {
    private static final MenuType<?>[] ROWS = {MenuType.GENERIC_9x1, MenuType.GENERIC_9x2, MenuType.GENERIC_9x3,
            MenuType.GENERIC_9x4, MenuType.GENERIC_9x5, MenuType.GENERIC_9x6};

    private Backpacks() {
    }

    /** The backpack in the "back" slot, if it has cargo space. */
    public static Optional<ItemStack> worn(Player player) {
        return CuriosApi.getCuriosInventory(player).flatMap(h -> h.getStacksHandler("back")).flatMap(sh -> {
            IItemHandler stacks = sh.getStacks();
            for (int i = 0; i < stacks.getSlots(); i++) {
                ItemStack s = stacks.getStackInSlot(i);
                if (cargo(s) > 0) {
                    return Optional.of(s);
                }
            }
            return Optional.empty();
        });
    }

    public static int cargo(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        Clothing c = stack.typeHolder().getData(WastelineDataMaps.CLOTHING);
        return c == null ? 0 : c.cargo();
    }

    public static void open(ServerPlayer player) {
        Optional<ItemStack> worn = worn(player);
        if (worn.isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.wasteline.no_backpack"));
            return;
        }
        ItemStack bag = worn.get();
        int rows = Math.clamp(cargo(bag) / 9, 1, 6);
        BackpackContainer container = new BackpackContainer(player, bag, rows * 9);
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new ChestMenu(ROWS[rows - 1], id, inv, container, rows),
                bag.getHoverName()));
    }

    /** Items inside a backpack stack (for weight). */
    public static List<ItemStack> contents(ItemStack bag) {
        ItemContainerContents contents = bag.get(DataComponents.CONTAINER);
        List<ItemStack> out = new ArrayList<>();
        if (contents != null) {
            contents.nonEmptyItemCopyStream().forEach(out::add);
        }
        return out;
    }

    /** A chest-like view of a worn backpack that writes every change straight back into the bag. */
    private static final class BackpackContainer extends SimpleContainer {
        private final Player player;
        private final ItemStack bag;
        private boolean loading = true;

        BackpackContainer(Player player, ItemStack bag, int size) {
            super(size);
            this.player = player;
            this.bag = bag;
            NonNullList<ItemStack> items = NonNullList.withSize(size, ItemStack.EMPTY);
            ItemContainerContents contents = bag.get(DataComponents.CONTAINER);
            if (contents != null) {
                contents.copyInto(items);
            }
            for (int i = 0; i < size; i++) {
                setItem(i, items.get(i));
            }
            loading = false;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (!loading) {
                save();
            }
        }

        private void save() {
            List<ItemStack> list = new ArrayList<>();
            for (int i = 0; i < getContainerSize(); i++) {
                list.add(getItem(i).copy());
            }
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(list));
        }

        @Override
        public boolean stillValid(Player p) {
            // Closes if the bag is taken off (the live stack is no longer in the back slot).
            return p == player && worn(p).map(s -> s == bag).orElse(false);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return cargo(stack) == 0; // no backpacks inside backpacks
        }
    }
}
