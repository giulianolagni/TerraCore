package com.terracore.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.terracore.livestock.Livestock;
import net.minecraft.world.entity.animal.sheep.Sheep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A lã não volta a crescer na ovelha que passa frio. O NeoForge não tem evento para o crescimento da lã. */
@Mixin(Sheep.class)
abstract class SheepMixin {
    @WrapWithCondition(method = "ate", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/sheep/Sheep;setSheared(Z)V"))
    private boolean terracore$keepSheared(Sheep sheep, boolean sheared) {
        return !Livestock.isStressed(sheep);
    }
}
