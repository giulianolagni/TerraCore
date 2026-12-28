package com.terracore.mixin;

import com.terracore.agriculture.Frost;
import com.terracore.agriculture.Irrigation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Verifica a geada e a seca a cada atualização da terra arada e aplica o alcance da irrigação definido na config. */
@Mixin(FarmlandBlock.class)
abstract class FarmlandBlockMixin {
    @Inject(method = "randomTick", at = @At("HEAD"))
    private void terracore$frost(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo callback) {
        Frost.onFarmlandTick(level, pos, random);
    }

    @Inject(method = "randomTick", at = @At("TAIL"))
    private void terracore$drought(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo callback) {
        Irrigation.dryOut(level, pos, random);
    }

    @ModifyConstant(method = "isNearWater", constant = {@Constant(intValue = -4), @Constant(intValue = 4)})
    private static int terracore$irrigationRadius(int original, LevelReader level, BlockPos pos) {
        return Integer.signum(original) * Irrigation.radius(level, pos, Math.abs(original));
    }
}
