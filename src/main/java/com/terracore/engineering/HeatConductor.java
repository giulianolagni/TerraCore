package com.terracore.engineering;

import net.minecraft.world.level.block.state.BlockState;

/** Bloco que entra na rede de calor. */
interface HeatConductor {
    HeatNode heatNode();

    static HeatNode of(BlockState state) {
        return state.getBlock() instanceof HeatConductor conductor ? conductor.heatNode() : HeatNode.NONE;
    }
}
