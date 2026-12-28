package com.terracore.core;

import com.terracore.TerraCore;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import org.jspecify.annotations.Nullable;

/** Regras comuns às consequências das necessidades do corpo: frio, calor, sede, fumaça, queimaduras e ferimentos. */
public final class Hardship {
    public static final ResourceKey<DamageType> HYPOTHERMIA = damageType("hypothermia");
    public static final ResourceKey<DamageType> HYPERTHERMIA = damageType("hyperthermia");
    public static final ResourceKey<DamageType> DEHYDRATION = damageType("dehydration");
    public static final ResourceKey<DamageType> SMOKE = damageType("smoke");
    public static final ResourceKey<DamageType> HOT_METAL = damageType("hot_metal");

    public static final ResourceKey<DamageType> BLEEDING = damageType("bleeding");
    public static final List<ResourceKey<DamageType>> DAMAGE_TYPES = List.of(HYPOTHERMIA, HYPERTHERMIA, DEHYDRATION, SMOKE, HOT_METAL, BLEEDING);

    /** Maior que qualquer intervalo de atualização, para o efeito não piscar. */
    private static final int EFFECT_TICKS = 400;
    private static final int RENEW_BELOW_TICKS = 240;

    private Hardship() {
    }

    private static ResourceKey<DamageType> damageType(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, TerraCore.id(name));
    }

    /** Se as necessidades do corpo valem para o jogador. Ficam de fora os modos criativo e espectador. */
    public static boolean appliesTo(ServerPlayer player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    /**
     * Fere o jogador com o mesmo limite da fome: nada no pacífico, até metade da vida no fácil, até meio coração no
     * normal, e sem limite no difícil.
     */
    public static void hurt(ServerPlayer player, ResourceKey<DamageType> type, double amount) {
        hurtDownTo(player, type, amount, 0);
    }

    /** Como {@link #hurt}, mas sem nunca deixar menos que {@code minHealth} de vida, seja qual for a dificuldade. */
    public static void hurtDownTo(ServerPlayer player, ResourceKey<DamageType> type, double amount, float minHealth) {
        Difficulty difficulty = player.level().getDifficulty();
        float floor = switch (difficulty) {
            case PEACEFUL -> Float.MAX_VALUE;
            case EASY -> 10;
            case NORMAL -> 1;
            case HARD -> 0;
        };
        float damage = (float) Math.min(amount, player.getHealth() - Math.max(floor, minHealth));
        if (damage > 0) {
            player.hurtServer(player.level(), player.damageSources().source(type), damage);
        }
    }

    /** Mantém o efeito ativo enquanto for chamado; renova só perto do fim, para não enviar um pacote por vez. */
    public static void hold(ServerPlayer player, Holder<MobEffect> effect, int amplifier) {
        @Nullable MobEffectInstance current = player.getEffect(effect);
        if (current != null && current.getAmplifier() == amplifier && current.getDuration() > RENEW_BELOW_TICKS) {
            return;
        }
        if (current != null && current.getAmplifier() != amplifier) {
            player.removeEffect(effect);
        }
        player.addEffect(new MobEffectInstance(effect, EFFECT_TICKS, amplifier, true, false, true));
    }

    public static void release(ServerPlayer player, Holder<MobEffect> effect) {
        if (player.hasEffect(effect)) {
            player.removeEffect(effect);
        }
    }
}
