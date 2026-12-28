package com.terracore.health;

import com.mojang.serialization.Codec;
import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import com.terracore.core.Hardship;
import com.terracore.core.Humidity;
import com.terracore.core.ModEffects;
import com.terracore.thermal.BodyMath;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** API da sede: hidratação do jogador, água não tratada e desidratação. */
public final class Thirst {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TerraCore.MOD_ID);

    /** Volta ao máximo depois da morte. */
    private static final Supplier<AttachmentType<Float>> HYDRATION = ATTACHMENT_TYPES.register("hydration",
            () -> AttachmentType.builder(() -> HydrationMath.MAX).serialize(Codec.FLOAT.fieldOf("hydration")).build());

    private static final double RAW_WATER_RISK = 0.3;
    private static final int SICKNESS_TICKS = 45 * 20;
    private static final double SLOWEST_RECOVERY = 0.1;
    private static final double PEACEFUL_REFILL_PER_SECOND = 1;
    private static final double DAMAGE_PER_SECOND = 0.25;

    private Thirst() {
    }

    /** Se a sede existe nesta config. */
    public static boolean isEnabled() {
        var config = ServerConfig.INSTANCE.health;
        return config.isEnabled() && config.thirstRateMultiplier.getAsDouble() > 0;
    }

    /** Hidratação de 0 a 20; sempre cheia com a sede desligada. */
    public static float of(ServerPlayer player) {
        return isEnabled() ? player.getData(HYDRATION) : HydrationMath.MAX;
    }

    public static void set(ServerPlayer player, float hydration) {
        player.setData(HYDRATION, HydrationMath.add(hydration, 0));
    }

    /**
     * Hidrata o jogador.
     *
     * @param safe se a água foi tratada; a crua às vezes causa mal-estar
     */
    public static void drink(ServerPlayer player, double amount, boolean safe) {
        var config = ServerConfig.INSTANCE.health;
        if (!config.isEnabled()) {
            return;
        }
        set(player, HydrationMath.add(player.getData(HYDRATION), amount));
        double risk = RAW_WATER_RISK * config.diseaseChanceMultiplier.getAsDouble();
        if (!safe && Hardship.appliesTo(player) && player.getRandom().nextDouble() < risk) {
            double recovery = Math.max(SLOWEST_RECOVERY, config.recoveryRateMultiplier.getAsDouble());
            player.addEffect(new MobEffectInstance(ModEffects.UPSET_STOMACH, (int) (SICKNESS_TICKS / recovery)));
        }
    }

    /** Gasta a hidratação e aplica a desidratação. */
    static void update(ServerPlayer player, double surroundings, double dryness, double seconds) {
        if (!isEnabled() || !Hardship.appliesTo(player)) {
            Hardship.release(player, ModEffects.DEHYDRATION);
            return;
        }
        float last = player.getData(HYDRATION);
        double humidity = Humidity.of(player.level(), player.blockPosition());
        double change = player.level().getDifficulty() == Difficulty.PEACEFUL
                ? PEACEFUL_REFILL_PER_SECOND
                : -HydrationMath.lossPerSecond(player.isSprinting(), player.hasEffect(ModEffects.UPSET_STOMACH),
                        BodyMath.humidHeat(surroundings, humidity), dryness,
                        ServerConfig.INSTANCE.health.thirstRateMultiplier.getAsDouble() * HydrationMath.aridityFactor(humidity));
        float hydration = HydrationMath.add(last, change * seconds);
        if (hydration != last) {
            player.setData(HYDRATION, hydration);
        }
        if (hydration > HydrationMath.THIRSTY) {
            Hardship.release(player, ModEffects.DEHYDRATION);
        } else {
            Hardship.hold(player, ModEffects.DEHYDRATION, hydration > 0 ? 0 : 1);
        }
    }

    /** Fere quem está totalmente desidratado, a cada quatro segundos. Chamado uma vez por segundo. */
    static void tickDamage(ServerPlayer player, int secondsAlive) {
        if (secondsAlive % 4 == 0 && isEnabled() && Hardship.appliesTo(player) && player.getData(HYDRATION) <= 0) {
            Hardship.hurt(player, Hardship.DEHYDRATION, DAMAGE_PER_SECOND * 4);
        }
    }
}
