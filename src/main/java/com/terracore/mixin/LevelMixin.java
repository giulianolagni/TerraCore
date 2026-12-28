package com.terracore.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.terracore.climate.ExtremeWeather;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Faz a lógica do jogo (fogo, plantações, entidades) tratar como neve a precipitação do inverno. */
@Mixin(Level.class)
abstract class LevelMixin {
    @ModifyReturnValue(method = "precipitationAt", at = @At("RETURN"))
    private Biome.Precipitation terracore$seasonalPrecipitation(Biome.Precipitation original, BlockPos pos) {
        return ExtremeWeather.adjustPrecipitation((Level) (Object) this, pos, original);
    }
}
