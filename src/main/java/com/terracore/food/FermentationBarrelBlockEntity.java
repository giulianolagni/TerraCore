package com.terracore.food;

import com.terracore.config.ServerConfig;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Barril de fermentação. O tempo passado com o chunk descarregado conta quando ele volta. */
public final class FermentationBarrelBlockEntity extends PreparationBlockEntity {
    public FermentationBarrelBlockEntity(BlockPos pos, BlockState state) {
        super(KitchenContent.FERMENTATION_BARREL_ENTITY.get(), pos, state, Set.of(PreparationMethod.FERMENTING));
    }

    @Override
    protected long workedTicks(long elapsed) {
        return Math.round(elapsed * ServerConfig.INSTANCE.food.fermentationSpeedMultiplier.getAsDouble());
    }

    @Override
    protected long ticksFor(int work) {
        double speed = ServerConfig.INSTANCE.food.fermentationSpeedMultiplier.getAsDouble();
        return speed > 0 ? (long) Math.ceil(work / speed) : Process.STOPPED;
    }

    @Override
    protected PreparationStatus conditionsFor(PreparationMethod method, ServerLevel level, BlockPos pos) {
        return PreparationStatus.WORKING;
    }
}
