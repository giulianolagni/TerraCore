package com.terraviva.climate;

import com.terraviva.TerraViva;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Empurra com o vento o que está ao ar livre.
 *
 * <p>Cada entidade é empurrada só onde o movimento dela é calculado: o jogador e o barco que ele conduz, no próprio
 * cliente; criaturas, no servidor; flechas e itens, nos dois lados, com o mesmo resultado.
 */
public final class WindPush {
    /** Entidades que o vento não move. */
    public static final TagKey<EntityType<?>> IMMUNE = TagKey.create(Registries.ENTITY_TYPE, TerraViva.id("wind_immune"));

    /** Distância até a qual uma parede do lado de onde vem o vento protege. */
    private static final double WINDBREAK_RANGE = 4;
    private static final double BEHIND_WINDBREAK = 0.2;
    private static final double SNEAKING = 0.4;
    private static final double MIN_SPEED = 1.0E-3;

    // Fração da diferença entre a velocidade do vento e a do corpo que é vencida a cada tick.
    private static final double GLIDER = 0.03;
    private static final double PROJECTILE = 0.02;
    private static final double LIGHT_OBJECT = 0.04;
    private static final double BODY = 0.03;
    private static final double BOAT = 0.015;

    private WindPush() {
    }

    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        Level level = entity.level();
        if (ExtremeWeather.get(level).wind().speed() == 0 || !isSimulatedHere(entity)) {
            return;
        }
        double grip = grip(entity);
        if (grip > 0) {
            Wind wind = ExtremeWeather.wind(level).scaled(exposure(entity));
            if (wind.speed() > MIN_SPEED) {
                entity.addDeltaMovement(push(entity.getDeltaMovement(), wind, grip));
            }
        }
    }

    private static boolean isSimulatedHere(Entity entity) {
        return entity.level().isClientSide() ? entity.canSimulateMovement() : !entity.isClientAuthoritative();
    }

    /**
     * Impulso de um tick. O vento leva o corpo na direção da própria velocidade, sem nunca ultrapassá-la, então a força
     * é limitada mesmo para o que quase não tem atrito. Contra o vento o impulso dobra, no máximo.
     */
    static Vec3 push(Vec3 motion, Wind wind, double grip) {
        double along = motion.x * wind.directionX() + motion.z * wind.directionZ();
        double impulse = Math.clamp(wind.speed() - along, 0, 2 * wind.speed()) * grip;
        return new Vec3(wind.directionX() * impulse, 0, wind.directionZ() * impulse);
    }

    /** Quanto o vento agarra a entidade. Zero para o que ele não move. */
    static double grip(Entity entity) {
        if (entity.is(IMMUNE) || entity.isPassenger() || entity.noPhysics || entity.isInWater() && !(entity instanceof AbstractBoat)) {
            return 0;
        }
        return switch (entity) {
            // Uma flecha cravada fica parada; em voo, ela sempre se move.
            case Projectile projectile -> projectile.getDeltaMovement().lengthSqr() < 1.0E-4 ? 0 : PROJECTILE;
            case ItemEntity item -> LIGHT_OBJECT;
            case ExperienceOrb orb -> LIGHT_OBJECT;
            case AbstractBoat boat -> BOAT;
            case LivingEntity living -> livingGrip(living);
            default -> 0;
        };
    }

    private static double livingGrip(LivingEntity living) {
        if (living.isSleeping() || living.onClimbable() || living instanceof Player player && (player.isSpectator() || player.getAbilities().flying)) {
            return 0;
        }
        if (living.isFallFlying()) {
            return GLIDER;
        }
        double steadiness = Math.clamp(living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
        return BODY * (1 - steadiness) * (living.isShiftKeyDown() ? SNEAKING : 1);
    }

    /** Fração do vento que chega à entidade: nada debaixo de um teto, pouco atrás de um muro. */
    static double exposure(Entity entity) {
        Level level = entity.level();
        Vec3 center = entity.getBoundingBox().getCenter();
        if (!Climate.isUnderOpenSky(level, BlockPos.containing(center))) {
            return 0;
        }
        Wind wind = ExtremeWeather.get(level).wind();
        Vec3 upwind = center.subtract(wind.directionX() * WINDBREAK_RANGE, 0, wind.directionZ() * WINDBREAK_RANGE);
        HitResult hit = level.clip(new ClipContext(center, upwind, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        return hit.getType() == HitResult.Type.MISS ? 1 : BEHIND_WINDBREAK;
    }
}
