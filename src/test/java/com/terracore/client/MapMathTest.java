package com.terracore.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalLong;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

/** Geometria do mapa e dos marcadores, a fila de chunks e a detecção de cavernas. */
class MapMathTest {
    private static final double DELTA = 1.0E-6;

    @Test
    void northIsUpUnlessTheMapTurns() {
        MapView still = new MapView(100, 50, 2, 0);
        assertEquals(20, still.screenX(110, 50), DELTA);
        assertEquals(-20, still.screenY(100, 40), DELTA, "o norte fica em cima");
        // Olhando para o leste (-90 graus), o leste vai para cima.
        MapView turned = new MapView(100, 50, 2, MapView.facingUp(-90));
        assertEquals(0, turned.screenX(110, 50), DELTA);
        assertEquals(-20, turned.screenY(110, 50), DELTA);
    }

    @Test
    void screenAndWorldAreInverse() {
        MapView view = new MapView(-300.5, 812, 0.6, 1.1);
        double x = view.screenX(-250, 900);
        double y = view.screenY(-250, 900);
        assertEquals(-250, view.worldX(x, y), DELTA);
        assertEquals(900, view.worldZ(x, y), DELTA);
    }

    @Test
    void zoomKeepsThePointUnderTheCursor() {
        MapView view = new MapView(0, 0, 1, 0);
        MapView closer = view.zoomedAt(4, 60, -30);
        assertEquals(view.worldX(60, -30), closer.worldX(60, -30), DELTA);
        assertEquals(view.worldZ(60, -30), closer.worldZ(60, -30), DELTA);
    }

    @Test
    void farthestZoomFitsTheTextureBudget() {
        double zoom = MapView.minZoom(1920, 1080, 160);
        double regions = (Math.ceil(1920 / (zoom * 256)) + 1) * (Math.ceil(1080 / (zoom * 256)) + 1);
        assertTrue(zoom < 1 && regions <= 160, zoom + ": " + regions);
    }

    @Test
    void shapeIsCutByTheRegion() {
        MapPolygon square = MapPolygon.rectangle(-10, -10, 10, 10);
        assertArrayEquals(new double[] {0, 0, 10, 10}, square.clip(0, 0, 100, 100).bounds(), DELTA);
        assertEquals(0, square.clip(20, 20, 30, 30).size(), "não se tocam");
        MapPolygon circle = MapPolygon.circle(10, 64);
        assertEquals(64, circle.clip(-50, -50, 50, 50).size(), "inteiro por dentro");
        assertEquals(area(circle), area(circle.clip(-50, -50, 0, 50)) + area(circle.clip(0, -50, 50, 50)), 1.0E-4, "as metades se completam");
        assertTrue(signedArea(circle) * signedArea(square) > 0, "os dois são desenhados no mesmo sentido");
    }

    private static double area(MapPolygon polygon) {
        return Math.abs(signedArea(polygon));
    }

    private static double signedArea(MapPolygon polygon) {
        double sum = 0;
        for (int i = 0; i < polygon.size(); i++) {
            int next = (i + 1) % polygon.size();
            sum += polygon.x(i) * polygon.y(next) - polygon.x(next) * polygon.y(i);
        }
        return sum / 2;
    }

    @Test
    void distantMarkersStayOnTheRim() {
        MapPolygon square = MapPolygon.rectangle(-10, -10, 10, 10);
        assertArrayEquals(new double[] {3, -4}, square.pullInside(3, -4), DELTA, "dentro, não se move");
        assertArrayEquals(new double[] {10, 5}, square.pullInside(100, 50), DELTA);
        double[] onCircle = MapPolygon.circle(10, 64).pullInside(-300, 400);
        assertEquals(10, Math.hypot(onCircle[0], onCircle[1]), 0.02);
        assertEquals(-0.75, onCircle[0] / onCircle[1], DELTA, "mantém a direção");
    }

    @Test
    void worldPointsLandOnTheScreen() {
        Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(90), 2, 0.05F, 1000);
        Vec3 camera = new Vec3(1000, 70, -500);
        ScreenProjection.Point center = ScreenProjection.project(projection, camera, camera.add(0, 0, -10), 400, 200).orElseThrow();
        assertEquals(200, center.x(), 0.01);
        assertEquals(100, center.y(), 0.01);
        ScreenProjection.Point corner = ScreenProjection.project(projection, camera, camera.add(20, 10, -10), 400, 200).orElseThrow();
        assertEquals(400, corner.x(), 0.01, "a 90 graus de abertura, na borda direita");
        assertEquals(0, corner.y(), 0.01, "e no alto");
        assertTrue(ScreenProjection.project(projection, camera, camera.add(0, 0, 10), 400, 200).isEmpty(), "atrás da câmera");
    }

    @Test
    void markersFadeWithDistance() {
        assertEquals(0, ScreenProjection.fade(1, 2000), DELTA, "em cima do lugar");
        assertEquals(1, ScreenProjection.fade(500, 2000), DELTA);
        assertEquals(0.5, ScreenProjection.fade(1500, 2000), DELTA);
        assertEquals(0, ScreenProjection.fade(2500, 2000), DELTA);
    }

    @Test
    void nearestChunkIsReadFirstAndNotTooOften() {
        ScanQueue queue = new ScanQueue();
        queue.add(5, 5, 100);
        queue.add(1, 0, 100);
        queue.add(1, 0, 100);
        assertEquals(2, queue.size());
        assertEquals(OptionalLong.of(ChunkPos.pack(1, 0)), queue.poll(0, 0, 100));
        queue.markScanned(ChunkPos.pack(1, 0), 100);
        queue.add(1, 0, 101);
        assertEquals(OptionalLong.of(ChunkPos.pack(5, 5)), queue.poll(0, 0, 101), "o mais próximo acabou de ser lido");
        assertEquals(OptionalLong.empty(), queue.poll(0, 0, 101));
        assertEquals(OptionalLong.of(ChunkPos.pack(1, 0)), queue.poll(0, 0, 100 + ScanQueue.COOLDOWN_TICKS));
        queue.refresh(1, 0, 150, 100);
        assertEquals(0, queue.size(), "a última leitura ainda é recente");
    }

    @Test
    void aRoofIsNotACave() {
        CaveDetector detector = new CaveDetector();
        for (int i = 0; i < 40; i++) {
            assertFalse(detector.tick(3, 0), "embaixo de um telhado");
            assertFalse(detector.tick(30, 7), "na boca de um desfiladeiro");
        }
        boolean underground = false;
        for (int i = 0; i < 20; i++) {
            underground = detector.tick(30, 0);
        }
        assertTrue(underground);
        assertTrue(detector.tick(30, 4), "um poço de luz não troca o mapa na hora");
    }

    @Test
    void zoomKeyCyclesThroughTheSteps() {
        assertEquals(1, MinimapMath.nextZoom(0.5));
        assertEquals(2, MinimapMath.nextZoom(1.25));
        assertEquals(0.5, MinimapMath.nextZoom(4));
        assertEquals(0.5, MinimapMath.nextZoom(8));
    }
}
