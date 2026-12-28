package com.terracore.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Dá acesso à temperatura do bioma corrigida pela altitude, que é privada. */
@Mixin(Biome.class)
public interface BiomeInvoker {
    @Invoker("getTemperature")
    float terracore$getTemperature(BlockPos pos, int seaLevel);
}
