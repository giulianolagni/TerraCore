package com.terracore.instrument;

import com.terracore.climate.Climate;
import com.terracore.climate.ExtremeWeather;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Guarda só o movimento da seta, que não é salvo: cada cliente o recalcula pelo vento, que é o mesmo para todos. */
public final class WeathervaneBlockEntity extends BlockEntity {
    private final VaneMotion motion;

    WeathervaneBlockEntity(BlockPos pos, BlockState state) {
        super(InstrumentContent.WEATHERVANE_ENTITY.get(), pos, state);
        Direction facing = state.getValue(WeathervaneBlock.FACING);
        this.motion = new VaneMotion(Math.atan2(facing.getStepZ(), facing.getStepX()));
    }

    /** Move a seta um tick. No jogo só roda no cliente. */
    public static void tick(Level level, BlockPos pos, BlockState state, WeathervaneBlockEntity vane) {
        vane.motion.tick(ExtremeWeather.wind(level), Climate.isUnderOpenSky(level, pos), level.getGameTime(), Math.floorMod(pos.hashCode(), 997));
    }

    public VaneMotion motion() {
        return this.motion;
    }
}
