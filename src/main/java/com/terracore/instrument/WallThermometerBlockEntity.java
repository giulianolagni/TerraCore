package com.terracore.instrument;

import com.terracore.climate.Climate;
import com.terracore.config.ServerConfig;
import com.terracore.shelter.ShelterState;
import com.terracore.shelter.Shelters;
import com.terracore.thermal.BodyMath;
import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Mede a temperatura no intervalo do clima. Nada é salvo: a marca fica no estado do bloco, e a primeira medida é imediata. */
public final class WallThermometerBlockEntity extends BlockEntity {
    private long nextMeasure = Long.MIN_VALUE;
    private OptionalDouble celsius = OptionalDouble.empty();

    WallThermometerBlockEntity(BlockPos pos, BlockState state) {
        super(InstrumentContent.WALL_THERMOMETER_ENTITY.get(), pos, state);
    }

    /** A última medida exata. A marca no bloco é arredondada. Vazia até a primeira medida, e no cliente. */
    public OptionalDouble celsius() {
        return this.celsius;
    }

    static void tick(Level level, BlockPos pos, BlockState state, WallThermometerBlockEntity thermometer) {
        long now = level.getGameTime();
        if (now < thermometer.nextMeasure || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        // Sem orçamento para varrer o cômodo neste tick, tenta de novo no próximo.
        @Nullable ShelterState shelter = Shelters.at(serverLevel, pos);
        if (shelter == null) {
            return;
        }
        thermometer.nextMeasure = now + ServerConfig.INSTANCE.climate.updateIntervalTicks.getAsInt();
        double celsius = BodyMath.surroundings(Climate.localTemperature(level, pos), shelter);
        thermometer.celsius = OptionalDouble.of(celsius);
        int current = state.getValue(WallThermometerBlock.READING);
        int reading = ThermometerMath.next(celsius, current);
        if (reading != current) {
            level.setBlockAndUpdate(pos, state.setValue(WallThermometerBlock.READING, reading));
        }
    }
}
