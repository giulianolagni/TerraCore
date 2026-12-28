package com.terraviva.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.terraviva.season.SeasonalClimate;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mostra neve, e não chuva, onde a estação esfriou o bioma. */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @ModifyReturnValue(method = "getPrecipitationAt", at = @At("RETURN"))
    private Biome.Precipitation terraviva$seasonalPrecipitation(Biome.Precipitation original, BlockPos pos) {
        return SeasonalClimate.adjustPrecipitation((ClientLevel) (Object) this, pos, original);
    }
}
