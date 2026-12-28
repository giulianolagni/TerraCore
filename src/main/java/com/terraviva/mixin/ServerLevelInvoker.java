package com.terraviva.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Escolhe o alvo de um raio com as regras do jogo. */
@Mixin(ServerLevel.class)
public interface ServerLevelInvoker {
    @Invoker("findLightningTargetAround")
    BlockPos terraviva$findLightningTargetAround(BlockPos pos);
}
