package com.terraviva.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Faz a planta-jarro consultar o evento de crescimento, que o NeoForge dispara para as outras plantações. */
@Mixin(PitcherCropBlock.class)
abstract class PitcherCropBlockMixin {
    @ModifyVariable(method = "randomTick", at = @At("STORE"), ordinal = 0)
    private boolean terraviva$fireGrowEvent(boolean grows, BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        return CommonHooks.canCropGrow(level, pos, state, grows);
    }
}
