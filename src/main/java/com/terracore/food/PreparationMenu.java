package com.terracore.food;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Menu da panela de ferro e do barril de fermentação: quatro ingredientes, os recipientes e o que ficou pronto. */
public final class PreparationMenu extends AbstractContainerMenu {
    private static final int SIZE = PreparationBlockEntity.SIZE;
    private static final int INVENTORY_END = SIZE + 27;
    private static final int HOTBAR_END = INVENTORY_END + 9;

    private final Container container;
    private final ContainerData data;

    /** Cópia do cliente, preenchida pelo servidor. */
    public PreparationMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(SIZE), new SimpleContainerData(PreparationBlockEntity.DATA_COUNT));
    }

    PreparationMenu(int containerId, Inventory inventory, Container container, ContainerData data) {
        super(KitchenContent.PREPARATION_MENU.get(), containerId);
        checkContainerSize(container, SIZE);
        checkContainerDataCount(data, PreparationBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        for (int slot = 0; slot < PreparationBlockEntity.INGREDIENTS; slot++) {
            this.addSlot(new FilteredSlot(container, slot, 30 + slot % 2 * 18, 17 + slot / 2 * 18, Slot.Section.INPUT));
        }
        this.addSlot(new FilteredSlot(container, PreparationBlockEntity.CONTAINER_SLOT, 80, 43, Slot.Section.INPUT));
        this.addSlot(new FilteredSlot(container, PreparationBlockEntity.OUTPUT_SLOT, 124, 26, Slot.Section.RESULT));
        this.addStandardInventorySlots(inventory, 8, 84);
        this.addDataSlots(data);
    }

    /** Andamento do preparo, de 0 a 1. */
    public float progress() {
        return Math.clamp((float) this.data.get(PreparationBlockEntity.DATA_PROGRESS) / PreparationBlockEntity.FULL_PROGRESS, 0, 1);
    }

    /** O que o preparo faz ou espera, para mostrar ao jogador. */
    public Component describeStatus() {
        PreparationStatus[] values = PreparationStatus.values();
        PreparationStatus status = values[Math.clamp(this.data.get(PreparationBlockEntity.DATA_STATUS), 0, values.length - 1)];
        if (status == PreparationStatus.NEEDS_CONTAINER) {
            ItemStack wanted = new ItemStack(BuiltInRegistries.ITEM.byId(this.data.get(PreparationBlockEntity.DATA_CONTAINER)));
            return Component.translatable(status.translationKey(), wanted.getItemName());
        }
        return Component.translatable(status.translationKey());
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = this.slots.get(slotIndex);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved;
        if (slotIndex < SIZE) {
            moved = this.moveItemStackTo(stack, SIZE, HOTBAR_END, slotIndex == PreparationBlockEntity.OUTPUT_SLOT);
        } else {
            moved = this.moveItemStackTo(stack, 0, PreparationBlockEntity.OUTPUT_SLOT, false)
                    || (slotIndex < INVENTORY_END ? this.moveItemStackTo(stack, INVENTORY_END, HOTBAR_END, false)
                            : this.moveItemStackTo(stack, SIZE, INVENTORY_END, false));
        }
        if (!moved) {
            return ItemStack.EMPTY;
        }
        slot.onQuickCraft(stack, original);
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }

    private static final class FilteredSlot extends Slot {
        FilteredSlot(Container container, int slot, int x, int y, Slot.Section section) {
            super(container, slot, x, y, section);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return PreparationBlockEntity.accepts(this.getContainerSlot(), stack);
        }
    }
}
