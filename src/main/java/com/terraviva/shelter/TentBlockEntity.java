package com.terraviva.shelter;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Item da tenda armada, com o nome e o que mais ele tiver. Só pode sair daqui uma vez. */
public final class TentBlockEntity extends BlockEntity {
    private ItemStack item = ItemStack.EMPTY;

    public TentBlockEntity(BlockPos pos, BlockState state) {
        super(ShelterContent.TENT_ENTITY.get(), pos, state);
    }

    void store(ItemStack stack) {
        this.item = stack;
        this.setChanged();
    }

    ItemStack take() {
        ItemStack taken = this.item;
        this.item = ItemStack.EMPTY;
        this.setChanged();
        return taken;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            Containers.dropItemStack(this.level, pos.getX(), pos.getY(), pos.getZ(), this.take());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.item = input.read("item", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("item", ItemStack.OPTIONAL_CODEC, this.item);
    }
}
