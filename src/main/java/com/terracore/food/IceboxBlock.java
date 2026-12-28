package com.terracore.food;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Caixa de gelo. */
public final class IceboxBlock extends PreservationBlock {
    /** Se há gelo mantendo o frio. */
    public static final BooleanProperty COLD = BooleanProperty.create("cold");

    IceboxBlock(BlockBehaviour.Properties properties) {
        super(properties, FoodContent.ICEBOX_ENTITY);
        this.registerDefaultState(this.stateDefinition.any().setValue(COLD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COLD);
    }
}
