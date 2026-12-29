package com.terracore.instrument;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Só existe para o calendário receber ticks e virar a folha. A página fica no estado do bloco. */
public final class WallCalendarBlockEntity extends BlockEntity {
    WallCalendarBlockEntity(BlockPos pos, BlockState state) {
        super(InstrumentContent.WALL_CALENDAR_ENTITY.get(), pos, state);
    }
}
