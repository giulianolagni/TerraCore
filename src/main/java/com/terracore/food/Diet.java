package com.terracore.food;

import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import com.terracore.core.Hardship;
import com.terracore.core.ModEffects;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/** API da nutrição: o que o jogador comeu e os bônus da dieta variada. */
public final class Diet {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TerraCore.MOD_ID);

    private static final Supplier<AttachmentType<Nutrition>> NUTRITION = ATTACHMENT_TYPES.register("nutrition",
            () -> AttachmentType.builder(() -> Nutrition.EMPTY).serialize(Nutrition.CODEC).copyOnDeath().build());

    private static final int REGENERATION_INTERVAL_TICKS = 200;
    private static final float REGENERATION = 1;
    private static final int SPOILED_HUNGER_TICKS = 600;
    private static final int SPOILED_NAUSEA_TICKS = 160;

    private Diet() {
    }

    private static boolean isEnabled() {
        var config = ServerConfig.INSTANCE.food;
        return config.isEnabled() && config.dietVarietyEnabled.getAsBoolean();
    }

    public static Nutrition of(ServerPlayer player) {
        return isEnabled() ? player.getData(NUTRITION) : Nutrition.EMPTY;
    }

    public static void set(ServerPlayer player, Nutrition nutrition) {
        player.setData(NUTRITION, nutrition);
    }

    /** Graus de resistência ao frio e ao calor que a dieta oferece agora. */
    public static double thermalTolerance(ServerPlayer player) {
        return Nutrition.thermalTolerance(of(player).tier());
    }

    public static List<NutritionGroup> groupsOf(ItemStack stack) {
        List<NutritionGroup> groups = new ArrayList<>();
        for (NutritionGroup group : NutritionGroup.values()) {
            if (stack.is(group.tag())) {
                groups.add(group);
            }
        }
        return groups;
    }

    /** Registra uma refeição terminada. A pilha é a de antes de comer. */
    static void onMeal(ServerPlayer player, ItemStack eaten) {
        if (!ServerConfig.INSTANCE.food.isEnabled()) {
            return;
        }
        if (eaten.is(FoodContent.SPOILED_FOOD) || FoodStacks.isSpoiled(eaten, SpoilageClock.now(player.level()))) {
            if (ServerConfig.INSTANCE.food.spoiledFoodEffectsEnabled.getAsBoolean()) {
                player.addEffect(new MobEffectInstance(MobEffects.HUNGER, SPOILED_HUNGER_TICKS));
                player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, SPOILED_NAUSEA_TICKS));
            }
            return;
        }
        MealEffect.apply(player, MealEffect.of(eaten));
        @Nullable FoodProperties food = eaten.get(DataComponents.FOOD);
        if (food != null && isEnabled()) {
            set(player, of(player).afterMeal(groupsOf(eaten), food.nutrition(), ServerConfig.INSTANCE.food.nutritionMultiplier.getAsDouble()));
        }
    }

    /** Gasta as reservas e mantém o bônus. */
    public static void update(ServerPlayer player, double seconds) {
        if (!isEnabled() || !Hardship.appliesTo(player)) {
            Hardship.release(player, ModEffects.NOURISHED);
            return;
        }
        Nutrition nutrition = player.getData(NUTRITION);
        if (!nutrition.equals(Nutrition.EMPTY)) {
            nutrition = nutrition.afterTime(seconds);
            set(player, nutrition);
        }
        int tier = nutrition.tier();
        if (tier == 0) {
            Hardship.release(player, ModEffects.NOURISHED);
        } else {
            Hardship.hold(player, ModEffects.NOURISHED, tier - 1);
        }
    }

    /** Regeneração leve do nível mais alto. Chamado uma vez por tick. */
    public static void tickRegeneration(ServerPlayer player) {
        if (player.tickCount % REGENERATION_INTERVAL_TICKS == 0 && player.getHealth() < player.getMaxHealth()
                && Hardship.appliesTo(player) && Nutrition.regenerates(of(player).tier())) {
            player.heal(REGENERATION);
        }
    }
}
