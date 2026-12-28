package com.terraviva.client;

import com.terraviva.TerraViva;
import com.terraviva.config.ClientConfig;
import com.terraviva.ecology.EcologyModule;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Pegadas na neve e na lama. Existem só no cliente, como partículas: nada muda no mundo nem é salvo. */
final class Footprints {
    private static final double RANGE = 28;
    /** Acima do chão o bastante para não piscar com ele. */
    private static final double LIFT = 0.012;

    private static final Identifier BOOT = TerraViva.id("footprint_boot");
    private static final Identifier PAW = TerraViva.id("footprint_paw");

    private static final Map<LivingEntity, FootprintMath.Walk> WALKS = new WeakHashMap<>();

    private Footprints() {
    }

    static void clear() {
        WALKS.clear();
    }

    static void tick(ClientLevel level) {
        int lifetime = lifetime();
        if (lifetime <= 0) {
            WALKS.clear();
            return;
        }
        Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof LivingEntity walker && walker.onGround() && !walker.isPassenger() && !walker.isInvisible() && !walker.isSpectator()
                    && walker.position().closerThan(camera, RANGE)) {
                walk(level, walker, lifetime);
            }
        }
    }

    private static int lifetime() {
        var config = ClientConfig.INSTANCE.visual;
        if (!config.isEnabled() || config.particleDensityMultiplier.getAsDouble() <= 0) {
            return 0;
        }
        double ticks = FootprintMath.LIFETIME_TICKS * config.footprintDurationMultiplier.getAsDouble();
        return (int) switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> ticks;
            case DECREASED -> ticks / 2;
            case MINIMAL -> 0;
        };
    }

    private static void walk(ClientLevel level, LivingEntity walker, int lifetime) {
        double width = walker.getBbWidth();
        FootprintMath.Walk walk = WALKS.computeIfAbsent(walker, entity -> new FootprintMath.Walk(entity.getX(), entity.getZ()));
        if (walk.advanceTo(walker.getX(), walker.getZ(), FootprintMath.stride(width))) {
            double yaw = Math.toRadians(walker.yBodyRot);
            double side = walk.isLeft() ? FootprintMath.sideOffset(width) : -FootprintMath.sideOffset(width);
            leavePrint(level, walker, walker.position().add(Math.cos(yaw) * side, 0, Math.sin(yaw) * side), lifetime);
        }
    }

    private static void leavePrint(ClientLevel level, LivingEntity walker, Vec3 foot, int lifetime) {
        // Quem anda na neve fina ou na lama afunda, e o chão é o próprio bloco dos pés; nos blocos inteiros, é o de baixo.
        BlockPos ground = BlockPos.containing(foot);
        if (!holdsPrints(level.getBlockState(ground))) {
            ground = BlockPos.containing(foot.x, foot.y - 0.1, foot.z);
        }
        BlockState state = level.getBlockState(ground);
        if (!holdsPrints(state)) {
            return;
        }
        // A colisão da neve e da lama é mais baixa que o desenho: a marca vai no topo do que se vê.
        double top = ground.getY() + state.getShape(level, ground).max(Direction.Axis.Y);
        boolean snow = state.is(EcologyModule.SNOWY_PRINTS);
        boolean upright = FootprintMath.isUpright(walker.getBbWidth(), walker.getBbHeight());
        TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(upright ? BOOT : PAW);
        FootprintParticle print = new FootprintParticle(level, new Vec3(foot.x, top + LIFT, foot.z), walker.yBodyRot,
                FootprintMath.halfSize(walker.getBbWidth()), ground, state, snow ? 0.4F : 0.85F, lifetime, sprite);
        if (snow) {
            print.setColor(0.42F, 0.5F, 0.66F);
        } else {
            print.setColor(0.05F, 0.04F, 0.035F);
        }
        Minecraft.getInstance().particleEngine.add(print);
    }

    private static boolean holdsPrints(BlockState state) {
        return state.is(EcologyModule.SNOWY_PRINTS) || state.is(EcologyModule.MUDDY_PRINTS);
    }
}
