package com.terracore.food;

import com.terracore.config.ServerConfig;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Inventário comum aos blocos de conservação. Alimento e insumo (sal, lenha ou gelo) dividem os mesmos espaços. */
public abstract class PreservationBlockEntity extends BaseContainerBlockEntity {
    private static final int SIZE = 27;

    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

    protected PreservationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    final void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (ServerConfig.INSTANCE.food.isEnabled()) {
            this.preserve(level, pos, state);
        }
    }

    /** Trata os alimentos. Chamado a cada tick, só com o módulo ativado. */
    protected abstract void preserve(ServerLevel level, BlockPos pos, BlockState state);

    /** O trabalho em andamento, ou nulo se o bloco só guarda ou não tem o que fazer. */
    public @Nullable Process process(ServerLevel level) {
        return null;
    }

    /** Quantos itens atendem ao filtro, somando as pilhas. */
    final int count(Predicate<ItemStack> filter) {
        return this.items.stream().filter(filter).mapToInt(ItemStack::getCount).sum();
    }

    /**
     * Troca {@code count} itens de um espaço pelo resultado, que se junta a uma pilha igual ou ocupa um espaço livre.
     * Devolve se coube; se não, nada muda.
     */
    final boolean convert(int slot, int count, ItemStack result) {
        ItemStack source = this.items.get(slot);
        int target = source.getCount() == count ? slot : -1;
        for (int i = 0; i < SIZE; i++) {
            ItemStack stack = this.items.get(i);
            if (i != slot && ItemStack.isSameItemSameComponents(stack, result) && stack.getCount() + result.getCount() <= stack.getMaxStackSize()) {
                stack.grow(result.getCount());
                source.shrink(count);
                this.setChanged();
                return true;
            }
            if (target < 0 && stack.isEmpty()) {
                target = i;
            }
        }
        if (target < 0) {
            return false;
        }
        source.shrink(count);
        this.items.set(target, result);
        this.setChanged();
        return true;
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return this.items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return ChestMenu.threeRows(containerId, inventory, this);
    }

    @Override
    protected Component getDefaultName() {
        return this.getBlockState().getBlock().getName();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, this.items);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
    }
}
