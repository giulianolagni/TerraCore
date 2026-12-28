package com.terracore.food;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import com.terracore.core.ModEffects;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import org.jspecify.annotations.Nullable;

/**
 * Efeito que uma comida ou bebida deixa por algum tempo, como o calor de uma sopa.
 *
 * @param level nível do efeito, a partir de 1
 */
public record MealEffect(Holder<MobEffect> effect, int level, int seconds) {
    private static final Codec<MealEffect> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").forGetter(MealEffect::effect),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("level", 1).forGetter(MealEffect::level),
            ExtraCodecs.POSITIVE_INT.fieldOf("seconds").forGetter(MealEffect::seconds)
    ).apply(instance, MealEffect::new));

    /** O data map {@code terracore:meal_effects}. */
    public static final DataMapType<Item, MealEffect> DATA_MAP = DataMapType.builder(TerraCore.id("meal_effects"), Registries.ITEM, CODEC)
            .synced(CODEC, true).build();

    /** O efeito com a duração da config, ou nulo se a comida não deixa nenhum. */
    public static @Nullable MobEffectInstance of(ItemStack stack) {
        @Nullable MealEffect meal = stack.isEmpty() ? null : stack.typeHolder().getData(DATA_MAP);
        return meal == null ? null : meal.instance();
    }

    /** Este efeito com a duração da config, ou nulo se ela a zera. */
    public @Nullable MobEffectInstance instance() {
        int ticks = (int) Math.round(this.seconds * 20 * ServerConfig.INSTANCE.food.mealEffectDurationMultiplier.getAsDouble());
        return ticks == 0 ? null : new MobEffectInstance(this.effect, ticks, this.level - 1);
    }

    /** Aplica o efeito. O calor de uma sopa e o frescor de um suco se anulam: vale o último. */
    public static void apply(ServerPlayer player, @Nullable MobEffectInstance effect) {
        if (effect == null) {
            return;
        }
        if (effect.is(ModEffects.INTERNAL_WARMTH)) {
            player.removeEffect(ModEffects.INTERNAL_COOLING);
        } else if (effect.is(ModEffects.INTERNAL_COOLING)) {
            player.removeEffect(ModEffects.INTERNAL_WARMTH);
        }
        player.addEffect(effect);
    }
}
