package com.terracore.mixin;

import com.terracore.village.WeatherShelter;
import com.terracore.village.WinterGuardian;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Acrescenta o abrigo ao cérebro do aldeão e o desconto aos preços. O NeoForge não tem evento para nenhum dos dois. */
@Mixin(Villager.class)
abstract class VillagerMixin {
    /** O cérebro é refeito quando o aldeão cresce ou troca de profissão, e sempre passa por aqui. */
    @Inject(method = "registerBrainGoals", at = @At("HEAD"))
    private void terracore$addWeatherShelter(Brain<Villager> brain, CallbackInfo callback) {
        WeatherShelter.addTo(brain);
    }

    /** Depois dos descontos do jogo e antes de os preços irem para a tela. */
    @Inject(method = "updateSpecialPrices", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/npc/villager/Villager;getTradingPlayer()Lnet/minecraft/world/entity/player/Player;"))
    private void terracore$applyWinterDiscount(Player player, CallbackInfo callback) {
        WinterGuardian.applyDiscount((Villager) (Object) this);
    }
}
