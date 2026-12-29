package com.terracore.client;

import com.terracore.atlas.MapRegion;

/**
 * Janela sobre o mapa: que ponto do mundo está no centro, quantos pixels da interface tem um bloco e quanto o mapa está
 * girado. Leva pontos do mundo para a tela e de volta.
 *
 * @param rotation giro do desenho em radianos, no sentido horário da tela. Com 0 o norte fica em cima
 */
record MapView(double centerX, double centerZ, double zoom, double rotation) {
    double screenX(double worldX, double worldZ) {
        return ((worldX - this.centerX) * Math.cos(this.rotation) - (worldZ - this.centerZ) * Math.sin(this.rotation)) * this.zoom;
    }

    double screenY(double worldX, double worldZ) {
        return ((worldX - this.centerX) * Math.sin(this.rotation) + (worldZ - this.centerZ) * Math.cos(this.rotation)) * this.zoom;
    }

    double worldX(double screenX, double screenY) {
        return this.centerX + (screenX * Math.cos(this.rotation) + screenY * Math.sin(this.rotation)) / this.zoom;
    }

    double worldZ(double screenX, double screenY) {
        return this.centerZ + (-screenX * Math.sin(this.rotation) + screenY * Math.cos(this.rotation)) / this.zoom;
    }

    /** Giro que põe em cima o rumo de quem olha para {@code yRot} graus. No jogo, 180 é o norte. */
    static double facingUp(float yRot) {
        return Math.toRadians(180 - yRot);
    }

    /** Aproxima ou afasta mantendo parado o ponto do mundo que está sob o cursor. Só para uma janela sem giro. */
    MapView zoomedAt(double newZoom, double cursorX, double cursorY) {
        double x = this.worldX(cursorX, cursorY);
        double z = this.worldZ(cursorX, cursorY);
        return new MapView(x - cursorX / newZoom, z - cursorY / newZoom, newZoom, this.rotation);
    }

    /** Menor aproximação em que cabem na tela no máximo {@code maxRegions} pedaços do mapa. */
    static double minZoom(int width, int height, int maxRegions) {
        double zoom = 1;
        while (zoom > 1 / 16.0 && regionsIn(width, zoom / 2) * regionsIn(height, zoom / 2) <= maxRegions) {
            zoom /= 2;
        }
        return zoom;
    }

    private static double regionsIn(int length, double zoom) {
        return Math.ceil(length / (zoom * MapRegion.SIZE)) + 1;
    }
}
