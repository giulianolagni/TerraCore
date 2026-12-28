package com.terraviva.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.terraviva.climate.ExtremeWeather;
import com.terraviva.disaster.LightningCondenserBlock;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Faz os caldeirões a céu aberto acumularem neve, e não água, quando neva pela estação, e atrai os raios para os condensadores. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @ModifyExpressionValue(method = "tickPrecipitation", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Biome.Precipitation terraviva$seasonalPrecipitation(Biome.Precipitation original, @Local(ordinal = 1) BlockPos topPos) {
        return ExtremeWeather.adjustPrecipitation((ServerLevel) (Object) this, topPos, original);
    }

    @ModifyReturnValue(method = "findLightningRod", at = @At("RETURN"))
    private Optional<BlockPos> terraviva$findCondenser(Optional<BlockPos> original, BlockPos center) {
        return LightningCondenserBlock.findTarget((ServerLevel) (Object) this, center, original);
    }
}
