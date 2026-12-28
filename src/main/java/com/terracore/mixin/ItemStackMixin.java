package com.terracore.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.terracore.forge.ToolCare;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Gasta o fio e aplica a têmpera quando um item se desgasta. O NeoForge só tem evento para o desgaste de armaduras. */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @ModifyReturnValue(method = "processDurabilityChange(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)I", at = @At("TAIL"))
    private int terracore$careForTools(int damage, int amount, ServerLevel level, @Nullable LivingEntity owner) {
        return amount > 0 ? ToolCare.onWorn((ItemStack) (Object) this, damage, level.getRandom()) : damage;
    }
}
