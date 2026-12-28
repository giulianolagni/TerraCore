package com.terracore.health;

import com.mojang.serialization.Codec;
import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import com.terracore.core.Hardship;
import com.terracore.core.ModEffects;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Fratura, sangramento e resfriado. Nenhum deles mata, todos passam sozinhos e cada um tem um remédio. */
public final class Injuries {
    /** Armas que cortam. */
    public static final TagKey<Item> CUTTING_WEAPONS = TagKey.create(Registries.ITEM, TerraCore.id("cutting_weapons"));
    /** Criaturas de garras ou presas, que cortam sem arma. */
    public static final TagKey<EntityType<?>> CUTTING_ATTACKERS = TagKey.create(Registries.ENTITY_TYPE, TerraCore.id("cutting_attackers"));

    /** Quanto falta para um resfriado, de 0 a 1. Zera com a morte. */
    private static final Supplier<AttachmentType<Float>> COLD_EXPOSURE = Thirst.ATTACHMENT_TYPES.register("cold_exposure",
            () -> AttachmentType.builder(() -> 0F).serialize(Codec.FLOAT.fieldOf("cold_exposure")).build());

    /** Sangrar nunca deixa o jogador com menos que isto. */
    static final float BLEEDING_FLOOR = 2;
    private static final int BLEEDING_INTERVAL_SECONDS = 5;
    private static final double BLEEDING_DAMAGE = 1;
    private static final double COLD_THERMAL_PENALTY = 2;
    private static final int SECONDS_BETWEEN_SNEEZES = 25;

    private Injuries() {
    }

    /** Chamado antes de os registros serem ligados ao barramento, para que o attachment desta classe já esteja neles. */
    static void register() {
        NeoForge.EVENT_BUS.addListener(Injuries::onDamaged);
    }

    private static void onDamaged(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !ServerConfig.INSTANCE.health.isEnabled() || !Hardship.appliesTo(player)) {
            return;
        }
        var config = ServerConfig.INSTANCE.health;
        double severity = config.injurySeverityMultiplier.getAsDouble();
        DamageSource source = event.getSource();
        float damage = event.getHealthDamage();
        if (source.is(DamageTypes.FALL) || source.is(DamageTypes.STALAGMITE)) {
            if (config.fracturesEnabled.getAsBoolean() && player.getRandom().nextDouble() < InjuryMath.fractureChance(damage, severity)) {
                afflict(player, ModEffects.FRACTURE, InjuryMath.FRACTURE_TICKS);
                player.level().playSound(null, player.blockPosition(), SoundEvents.SKELETON_HURT, SoundSource.PLAYERS, 1, 0.6F);
            }
        } else if (config.bleedingEnabled.getAsBoolean() && isCut(source)
                && player.getRandom().nextDouble() < InjuryMath.bleedingChance(damage, severity)) {
            afflict(player, ModEffects.BLEEDING, InjuryMath.BLEEDING_TICKS);
        }
    }

    /** Se o golpe foi dado de perto por uma lâmina ou por garras. Projéteis e explosões não cortam. */
    private static boolean isCut(DamageSource source) {
        if (!source.isDirect() || !(source.getEntity() instanceof LivingEntity attacker)) {
            return false;
        }
        ItemStack weapon = source.getWeaponItem();
        return weapon != null && weapon.is(CUTTING_WEAPONS) || attacker.is(CUTTING_ATTACKERS);
    }

    /** Aplica o mal pela duração da config, sempre no primeiro nível. */
    static void afflict(ServerPlayer player, Holder<MobEffect> effect, int ticks) {
        int duration = InjuryMath.duration(ticks, ServerConfig.INSTANCE.health.recoveryRateMultiplier.getAsDouble());
        player.addEffect(new MobEffectInstance(effect, duration));
    }

    /**
     * Avança os males do jogador. Chamado uma vez por segundo.
     *
     * @param wetness umidade das roupas, de 0 a 1
     * @param felt    temperatura em volta, já com a proteção da roupa
     */
    static void update(ServerPlayer player, double wetness, double felt, int secondsAlive) {
        var config = ServerConfig.INSTANCE.health;
        boolean enabled = config.isEnabled();
        if (!enabled || !config.fracturesEnabled.getAsBoolean()) {
            Hardship.release(player, ModEffects.FRACTURE);
        }
        if (!enabled || !config.bleedingEnabled.getAsBoolean()) {
            Hardship.release(player, ModEffects.BLEEDING);
        } else if (secondsAlive % BLEEDING_INTERVAL_SECONDS == 0 && player.hasEffect(ModEffects.BLEEDING) && Hardship.appliesTo(player)) {
            Hardship.hurtDownTo(player, Hardship.BLEEDING, BLEEDING_DAMAGE, BLEEDING_FLOOR);
        }
        if (!enabled || !config.coldsEnabled.getAsBoolean()) {
            Hardship.release(player, ModEffects.COMMON_COLD);
            resetExposure(player);
        } else if (Hardship.appliesTo(player)) {
            updateCold(player, wetness, felt);
        }
    }

    private static void updateCold(ServerPlayer player, double wetness, double felt) {
        if (player.hasEffect(ModEffects.COMMON_COLD)) {
            if (player.getRandom().nextInt(SECONDS_BETWEEN_SNEEZES) == 0) {
                player.level().playSound(null, player.blockPosition(), SoundEvents.PANDA_SNEEZE, SoundSource.PLAYERS, 0.4F, 1.4F);
            }
            return;
        }
        float last = coldExposure(player);
        float exposure = (float) InjuryMath.exposure(last, wetness, felt, 1);
        if (exposure >= 1) {
            exposure = 0;
            if (player.getRandom().nextDouble() < InjuryMath.COLD_CHANCE * ServerConfig.INSTANCE.health.diseaseChanceMultiplier.getAsDouble()) {
                afflict(player, ModEffects.COMMON_COLD, InjuryMath.COLD_TICKS);
            }
        }
        if (exposure != last) {
            setColdExposure(player, exposure);
        }
    }

    public static float coldExposure(ServerPlayer player) {
        return player.getData(COLD_EXPOSURE);
    }

    public static void setColdExposure(ServerPlayer player, float exposure) {
        player.setData(COLD_EXPOSURE, exposure);
    }

    static void resetExposure(ServerPlayer player) {
        if (coldExposure(player) != 0) {
            setColdExposure(player, 0);
        }
    }

    /** Graus de resistência térmica que o resfriado tira. */
    static double thermalPenalty(ServerPlayer player) {
        return player.hasEffect(ModEffects.COMMON_COLD) ? COLD_THERMAL_PENALTY : 0;
    }
}
