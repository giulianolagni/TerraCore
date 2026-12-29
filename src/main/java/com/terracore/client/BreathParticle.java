package com.terracore.client;

import java.util.Optional;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.ParticleLimit;
import net.minecraft.world.phys.Vec3;

/** Uma baforada que se abre, sobe devagar e se desfaz. */
final class BreathParticle extends SingleQuadParticle {
    private static final ParticleLimit LIMIT = new ParticleLimit(200);
    private static final int LIFETIME = 16;
    private static final float START_SIZE = 0.05F;
    private static final float GROWTH = 0.11F;
    private static final float MAX_ALPHA = 0.4F;

    private final float density;

    /** @param density opacidade relativa, de 0 a 1 */
    BreathParticle(ClientLevel level, Vec3 mouth, Vec3 velocity, float density, TextureAtlasSprite sprite) {
        super(level, mouth.x, mouth.y, mouth.z, sprite);
        this.density = density;
        this.setParticleSpeed(velocity.x, velocity.y, velocity.z);
        this.lifetime = LIFETIME + this.random.nextInt(LIFETIME / 2);
        this.gravity = -0.01F;
        this.friction = 0.88F;
        this.hasPhysics = false;
        this.quadSize = START_SIZE;
        this.setAlpha(0);
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
        float progress = Math.clamp((this.age + partialTick) / this.lifetime, 0, 1);
        this.quadSize = START_SIZE + GROWTH * progress;
        this.setAlpha(MAX_ALPHA * this.density * (1 - progress) * Math.min(1, progress * 6));
        super.extract(state, camera, partialTick);
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    @Override
    public Optional<ParticleLimit> getParticleLimit() {
        return Optional.of(LIMIT);
    }
}
