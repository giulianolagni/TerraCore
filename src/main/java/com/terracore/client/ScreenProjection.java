package com.terracore.client;

import java.util.Optional;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

/** Leva um ponto do mundo para a tela, para desenhar marcadores com a interface em vez de geometria no mundo. */
final class ScreenProjection {
    private static final float MIN_DEPTH = 0.05F;

    private ScreenProjection() {
    }

    /**
     * Posição do ponto em pixels da interface, que pode cair fora da tela.
     *
     * @param viewProjection rotação da câmera seguida da projeção, sem a posição dela
     * @return vazio se o ponto está atrás da câmera
     */
    static Optional<Point> project(Matrix4fc viewProjection, Vec3 camera, Vec3 target, int screenWidth, int screenHeight) {
        Vector4f clip = viewProjection.transform(new Vector4f((float) (target.x - camera.x), (float) (target.y - camera.y),
                (float) (target.z - camera.z), 1));
        if (clip.w < MIN_DEPTH) {
            return Optional.empty();
        }
        return Optional.of(new Point((clip.x / clip.w + 1) / 2 * screenWidth, (1 - clip.y / clip.w) / 2 * screenHeight));
    }

    /**
     * Opacidade de um marcador: some ao chegar em cima dele, para não tapar a vista, e aos poucos na segunda metade do
     * alcance.
     */
    static double fade(double distance, double maxDistance) {
        double near = Math.clamp((distance - 2) / 4, 0, 1);
        double far = Math.clamp((maxDistance - distance) / (maxDistance / 2), 0, 1);
        return near * far;
    }

    record Point(double x, double y) {
        boolean isNear(double otherX, double otherY, double distance) {
            return Math.hypot(this.x - otherX, this.y - otherY) <= distance;
        }

        boolean isWithin(int width, int height, int margin) {
            return this.x >= -margin && this.x <= width + margin && this.y >= -margin && this.y <= height + margin;
        }
    }
}
