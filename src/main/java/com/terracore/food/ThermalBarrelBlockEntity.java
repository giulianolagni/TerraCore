package com.terracore.food;

import com.terracore.climate.Climate;
import com.terracore.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Barril térmico: a parede dupla mantém os alimentos frescos em qualquer clima, sem gelo nem combustível. */
public final class ThermalBarrelBlockEntity extends PreservationBlockEntity {
    private static final int INTERVAL_TICKS = 100;

    public ThermalBarrelBlockEntity(BlockPos pos, BlockState state) {
        super(FoodContent.THERMAL_BARREL_ENTITY.get(), pos, state);
    }

    @Override
    protected void preserve(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getGameTime() % INTERVAL_TICKS == 0) {
            double climate = SpoilageMath.insulatedClimate(Climate.typicalTemperature(level, pos), ServerConfig.INSTANCE.food.preservationMultiplier.getAsDouble())
                    * FoodStorage.humidityAt(level, pos);
            FoodStorage.refresh(this, new FoodStorage.Place(climate, FoodStorage.isCellar(level, pos)), SpoilageClock.now(level));
        }
    }
}
