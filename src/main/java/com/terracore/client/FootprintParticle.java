package com.terracore.client;

import java.util.Optional;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleLimit;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Marca deitada no chão, que some com o tempo ou quando o bloco debaixo dela muda. */
final class FootprintParticle extends SingleQuadParticle {
    private static final ParticleLimit LIMIT = new ParticleLimit(800);

    private final Quaternionf rotation;
    private final BlockPos groundPos;
    private final BlockState ground;
    private final float strength;

    /**
     * @param yaw      direção em que a pegada aponta, em graus
     * @param strength opacidade da marca recém-feita
     */
    FootprintParticle(ClientLevel level, Vec3 pos, float yaw, float halfSize, BlockPos groundPos, BlockState ground, float strength, int lifetime,
            TextureAtlasSprite sprite) {
        super(level, pos.x, pos.y, pos.z, sprite);
        // O quadro nasce de frente para o sul. Deitado para trás ele olha para cima, com o topo da textura à frente.
        this.rotation = new Quaternionf().rotationY((float) (Math.PI - Math.toRadians(yaw))).rotateX((float) (-Math.PI / 2));
        this.groundPos = groundPos;
        this.ground = ground;
        this.strength = strength;
        this.quadSize = halfSize;
        this.lifetime = lifetime;
        this.hasPhysics = false;
        this.setAlpha(strength);
    }

    @Override
    public void tick() {
        if (this.age++ >= this.lifetime || this.level.getBlockState(this.groundPos) != this.ground) {
            this.remove();
        }
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
        this.setAlpha(this.strength * FootprintMath.opacity(this.age + partialTick, this.lifetime));
        this.extractRotatedQuad(state, camera, this.rotation, partialTick);
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    /** O mundo inteiro não passa desta quantidade: as novas esperam as antigas sumirem. */
    @Override
    public Optional<ParticleLimit> getParticleLimit() {
        return Optional.of(LIMIT);
    }
}
