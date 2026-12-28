package com.terracore.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.terracore.climate.ExtremeWeather;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mostra neve, e não chuva, onde a estação esfriou o bioma. */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @ModifyReturnValue(method = "getPrecipitationAt", at = @At("RETURN"))
    private Biome.Precipitation terracore$seasonalPrecipitation(Biome.Precipitation original, BlockPos pos) {
        return ExtremeWeather.adjustPrecipitation((ClientLevel) (Object) this, pos, original);
    }
}
