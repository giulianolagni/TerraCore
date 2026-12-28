package com.terracore.client;

import com.terracore.TerraCore;
import com.terracore.climate.Climate;
import com.terracore.config.ClientConfig;
import com.terracore.ecology.EcologyModule;
import com.terracore.health.VitalsPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Vapor na boca de jogadores e animais quando o ar está gelado. */
final class BreathVapor {
    private static final Identifier SPRITE = TerraCore.id("breath");
    private static final double RANGE = 16;
    private static final double SPEED = 0.045;
    /** Partículas por tick de saída do ar. */
    private static final double PUFFS_PER_TICK = 0.6;
    /** A boca fica um pouco abaixo dos olhos. */
    private static final double MOUTH_DROP = 0.12;

    private BreathVapor() {
    }

    static void tick(ClientLevel level) {
        var config = ClientConfig.INSTANCE.visual;
        double density = Particles.density();
        if (!config.isEnabled() || !config.breathVapor.getAsBoolean() || density <= 0) {
            return;
        }
        Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && MicroEffectMath.exhales(living.getId(), living.tickCount) && breathes(living)
                    && living.position().closerThan(camera, RANGE) && level.getRandom().nextDouble() < PUFFS_PER_TICK * density) {
                exhale(level, living);
            }
        }
    }

    private static boolean breathes(LivingEntity entity) {
        return (entity instanceof Player || entity instanceof Animal && !entity.is(EcologyModule.NO_BREATH_VAPOR))
                && entity.isAlive() && !entity.isInvisible() && !entity.isSpectator() && !entity.isUnderWater();
    }

    private static void exhale(ClientLevel level, LivingEntity entity) {
        double vapor = MicroEffectMath.vapor(airAround(level, entity));
        if (vapor <= 0) {
            return;
        }
        Vec3 look = entity.getViewVector(1);
        // O focinho dos animais fica à frente do corpo; o rosto do jogador, dentro dele.
        double reach = entity.getBbWidth() * (entity instanceof Player ? 0.5 : 0.8);
        Vec3 mouth = entity.getEyePosition().add(look.scale(reach)).subtract(0, MOUTH_DROP * entity.getScale(), 0);
        RandomSource random = level.getRandom();
        Vec3 velocity = look.scale(SPEED).add(entity.getDeltaMovement().multiply(0.5, 0, 0.5))
                .add(random.triangle(0, 0.008), random.triangle(0, 0.008), random.triangle(0, 0.008));
        TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(SPRITE);
        Minecraft.getInstance().particleEngine.add(new BreathParticle(level, mouth, velocity, (float) vapor, sprite));
    }

    /** O jogador sabe pelo servidor quanto a casa em que está é quente; para os demais, vale o ar de fora. */
    private static double airAround(ClientLevel level, LivingEntity entity) {
        @Nullable VitalsPayload vitals = ClientVitals.inAnyMode();
        return entity == Minecraft.getInstance().player && vitals != null ? vitals.ambient()
                : Climate.airTemperature(level, BlockPos.containing(entity.getEyePosition()));
    }
}
