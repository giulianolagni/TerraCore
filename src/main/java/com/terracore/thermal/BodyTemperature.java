package com.terracore.thermal;

import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import com.terracore.core.Hardship;
import com.terracore.core.Humidity;
import com.terracore.core.ModEffects;
import com.terracore.shelter.ShelterState;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.jspecify.annotations.Nullable;

/** API do módulo térmico: temperatura corporal, roupas molhadas e seus efeitos. */
public final class BodyTemperature {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TerraCore.MOD_ID);

    /** Volta ao normal depois da morte. */
    private static final Supplier<AttachmentType<BodyState>> BODY = ATTACHMENT_TYPES.register("body_temperature",
            () -> AttachmentType.builder(() -> BodyState.NORMAL).serialize(BodyState.CODEC).build());

    private static final double DAMAGE_PER_SECOND = 0.25;
    private static final int DAMAGE_INTERVAL_TICKS = 80;
    private static final double POWDER_SNOW_COOLING = 10;
    private static final double BURNING_WARMING = 20;

    private BodyTemperature() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENT_TYPES.register(modBus);
        ClothingContent.register(modBus);
        ClimateSuit.register(modBus);
        Clothing.COMPONENTS.register(modBus);
        modBus.addListener(RegisterDataMapTypesEvent.class, event -> event.register(Clothing.INSULATION));
        LineClothingRecipe.SERIALIZERS.register(modBus);
    }

    public static BodyState of(ServerPlayer player) {
        return ServerConfig.INSTANCE.thermal.isEnabled() ? player.getData(BODY) : BodyState.NORMAL;
    }

    public static void set(ServerPlayer player, BodyState state) {
        player.setData(BODY, state);
    }

    /** Devolve calor a um corpo frio, como faz uma bebida quente. Nunca passa da temperatura normal. */
    public static void warm(ServerPlayer player, double degrees) {
        BodyState body = player.getData(BODY);
        if (ServerConfig.INSTANCE.thermal.isEnabled() && body.temperature() < BodyMath.NORMAL) {
            double temperature = Math.min(BodyMath.NORMAL, body.temperature() + degrees);
            player.setData(BODY, new BodyState(temperature, body.wetness(), ThermalStage.of(temperature, body.stage())));
        }
    }

    /**
     * Avança a temperatura corporal e mantém o efeito do estágio atual.
     *
     * @param outdoors  temperatura do ar, sem abrigo
     * @param tolerance graus de resistência térmica
     * @param seconds   tempo decorrido
     */
    public static BodyState update(ServerPlayer player, double outdoors, ShelterState shelter, double tolerance, double seconds) {
        var config = ServerConfig.INSTANCE.thermal;
        if (!config.isEnabled() || !Hardship.appliesTo(player)) {
            releaseEffects(player);
            return of(player);
        }
        BodyState last = player.getData(BODY);
        double surroundings = BodyMath.surroundings(outdoors, shelter);
        double wetness = BodyMath.wetness(last.wetness(), player.isInWater(), player.isInWaterOrRain(), surroundings, seconds);
        double contact = extremeContact(player, BodyMath.humidHeat(surroundings, Humidity.of(player.level(), player.blockPosition())));
        Insulation clothing = ClimateSuit.regulate(player, contact, Clothing.wornBy(player).plus(BodyMath.mealInsulation(
                effectLevel(player, ModEffects.INTERNAL_WARMTH), effectLevel(player, ModEffects.INTERNAL_COOLING))), tolerance, seconds);
        double felt = BodyMath.felt(contact, clothing, wetness,
                config.wetnessMultiplier.getAsDouble(), tolerance);
        if (player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            felt = Math.min(felt, BodyMath.COMFORT_HIGH);
        }
        double temperature = BodyMath.approach(last.temperature(), BodyMath.equilibrium(felt, tolerance), seconds,
                config.heatExchangeMultiplier.getAsDouble());
        BodyState state = new BodyState(temperature, wetness, ThermalStage.of(temperature, last.stage()));
        player.setData(BODY, state);
        applyStage(player, state.stage());
        return state;
    }

    /** Nível de um efeito, a partir de 1, ou zero para quem não o tem. */
    private static int effectLevel(ServerPlayer player, Holder<MobEffect> effect) {
        @Nullable MobEffectInstance active = player.getEffect(effect);
        return active == null ? 0 : active.getAmplifier() + 1;
    }

    private static double extremeContact(ServerPlayer player, double surroundings) {
        if (player.isOnFire()) {
            return surroundings + BURNING_WARMING;
        }
        return player.isInPowderSnow ? surroundings - POWDER_SNOW_COOLING : surroundings;
    }

    /** Fere quem está em hipotermia ou hipertermia. Chamado uma vez por tick. */
    public static void tickDamage(ServerPlayer player) {
        var config = ServerConfig.INSTANCE.thermal;
        if (player.tickCount % DAMAGE_INTERVAL_TICKS != 0 || !config.isEnabled() || !Hardship.appliesTo(player)) {
            return;
        }
        double damage = DAMAGE_PER_SECOND * DAMAGE_INTERVAL_TICKS / 20;
        switch (player.getData(BODY).stage()) {
            case HYPOTHERMIA -> Hardship.hurt(player, Hardship.HYPOTHERMIA, damage * config.coldDamageMultiplier.getAsDouble());
            case HYPERTHERMIA -> Hardship.hurt(player, Hardship.HYPERTHERMIA, damage * config.heatDamageMultiplier.getAsDouble());
            default -> {
            }
        }
    }

    private static void applyStage(ServerPlayer player, ThermalStage current) {
        for (ThermalStage stage : ThermalStage.values()) {
            var effect = stage.effect();
            if (effect != null) {
                if (stage == current) {
                    Hardship.hold(player, effect, 0);
                } else {
                    Hardship.release(player, effect);
                }
            }
        }
    }

    private static void releaseEffects(ServerPlayer player) {
        applyStage(player, ThermalStage.COMFORTABLE);
    }
}
