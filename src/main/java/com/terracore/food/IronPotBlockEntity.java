package com.terracore.food;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Panela de ferro. O preparo para com o chunk descarregado, porque ninguém está cuidando do fogo. */
public final class IronPotBlockEntity extends PreparationBlockEntity {
    public IronPotBlockEntity(BlockPos pos, BlockState state) {
        super(KitchenContent.IRON_POT_ENTITY.get(), pos, state, Set.of(PreparationMethod.HOT, PreparationMethod.COLD));
    }

    @Override
    protected long workedTicks(long elapsed) {
        return Math.min(elapsed, INTERVAL_TICKS);
    }

    @Override
    protected PreparationStatus conditionsFor(PreparationMethod method, ServerLevel level, BlockPos pos) {
        boolean heated = IronPotBlock.isHeated(level, pos);
        if (method == PreparationMethod.HOT) {
            return heated ? PreparationStatus.WORKING : PreparationStatus.NEEDS_FIRE;
        }
        return heated ? PreparationStatus.TOO_HOT : PreparationStatus.WORKING;
    }
}
