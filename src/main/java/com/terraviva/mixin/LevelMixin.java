package com.terraviva.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.terraviva.season.SeasonalClimate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Faz a lógica do jogo (fogo, plantações, entidades) tratar como neve a precipitação do inverno. */
@Mixin(Level.class)
abstract class LevelMixin {
    @ModifyReturnValue(method = "precipitationAt", at = @At("RETURN"))
    private Biome.Precipitation terraviva$seasonalPrecipitation(Biome.Precipitation original, BlockPos pos) {
        return SeasonalClimate.adjustPrecipitation((Level) (Object) this, pos, original);
    }
}
