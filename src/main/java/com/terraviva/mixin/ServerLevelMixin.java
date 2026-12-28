package com.terraviva.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.terraviva.climate.ExtremeWeather;
import com.terraviva.core.HeatZones;
import com.terraviva.disaster.LightningCondenserBlock;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Faz os caldeirões a céu aberto acumularem neve, e não água, quando neva pela estação, impede gelo e neve nas áreas
 * aquecidas e atrai os raios para os condensadores.
 */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @ModifyExpressionValue(method = "tickPrecipitation", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Biome.Precipitation terraviva$seasonalPrecipitation(Biome.Precipitation original, @Local(ordinal = 1) BlockPos topPos) {
        return ExtremeWeather.adjustPrecipitation((ServerLevel) (Object) this, topPos, original);
    }

    /** Os biomas frios por natureza congelam por aqui, e não pelas regras de estação do mod. */
    @ModifyExpressionValue(method = "tickPrecipitation", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;shouldSnow(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z")})
    private boolean terraviva$heatedArea(boolean original, @Local(ordinal = 1) BlockPos topPos) {
        return original && !HeatZones.preventsFreezing((ServerLevel) (Object) this, topPos);
    }

    @ModifyReturnValue(method = "findLightningRod", at = @At("RETURN"))
    private Optional<BlockPos> terraviva$findCondenser(Optional<BlockPos> original, BlockPos center) {
        return LightningCondenserBlock.findTarget((ServerLevel) (Object) this, center, original);
    }
}
