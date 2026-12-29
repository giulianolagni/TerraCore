package com.terracore.client;

import java.util.Arrays;

/** Polígono convexo no plano, com os vértices em pares {@code x, y}. Dá a forma do minimapa e a recorta em cada região. */
record MapPolygon(double[] points) {
    /** Na ordem em que o jogo desenha os retângulos da interface: do alto à esquerda, para baixo. */
    static MapPolygon rectangle(double x0, double y0, double x1, double y1) {
        return new MapPolygon(new double[] {x0, y0, x0, y1, x1, y1, x1, y0});
    }

    static MapPolygon circle(double radius, int sides) {
        double[] points = new double[2 * sides];
        for (int i = 0; i < sides; i++) {
            double angle = 2 * Math.PI * i / sides;
            points[2 * i] = -Math.sin(angle) * radius;
            points[2 * i + 1] = -Math.cos(angle) * radius;
        }
        return new MapPolygon(points);
    }

    int size() {
        return this.points.length / 2;
    }

    double x(int vertex) {
        return this.points[2 * vertex];
    }

    double y(int vertex) {
        return this.points[2 * vertex + 1];
    }

    /** O mesmo polígono em coordenadas do mundo, para um desenho centrado na origem da tela. */
    MapPolygon toWorld(MapView view) {
        double[] world = new double[this.points.length];
        for (int i = 0; i < this.size(); i++) {
            world[2 * i] = view.worldX(this.x(i), this.y(i));
            world[2 * i + 1] = view.worldZ(this.x(i), this.y(i));
        }
        return new MapPolygon(world);
    }

    /** {@code minX, minY, maxX, maxY}. */
    double[] bounds() {
        double[] bounds = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int i = 0; i < this.size(); i++) {
            bounds[0] = Math.min(bounds[0], this.x(i));
            bounds[1] = Math.min(bounds[1], this.y(i));
            bounds[2] = Math.max(bounds[2], this.x(i));
            bounds[3] = Math.max(bounds[3], this.y(i));
        }
        return bounds;
    }

    /** A parte dentro do retângulo, com a ordem dos vértices mantida. Vazia se não se tocam. */
    MapPolygon clip(double x0, double y0, double x1, double y1) {
        return this.clipAxis(0, x0, 1).clipAxis(0, x1, -1).clipAxis(1, y0, 1).clipAxis(1, y1, -1);
    }

    /** Fica com o lado de {@code limit} para onde {@code side} aponta, no eixo x (0) ou y (1). */
    private MapPolygon clipAxis(int axis, double limit, int side) {
        // Um polígono convexo cortado por uma reta ganha no máximo um vértice.
        double[] kept = new double[this.points.length + 2];
        int length = 0;
        for (int i = 0; i < this.size(); i++) {
            int next = (i + 1) % this.size();
            double from = (this.points[2 * i + axis] - limit) * side;
            double to = (this.points[2 * next + axis] - limit) * side;
            if (from >= 0) {
                kept = ensure(kept, length);
                kept[length++] = this.x(i);
                kept[length++] = this.y(i);
            }
            if (from > 0 && to < 0 || from < 0 && to > 0) {
                double fraction = from / (from - to);
                kept = ensure(kept, length);
                kept[length++] = this.x(i) + (this.x(next) - this.x(i)) * fraction;
                kept[length++] = this.y(i) + (this.y(next) - this.y(i)) * fraction;
            }
        }
        return new MapPolygon(Arrays.copyOf(kept, length));
    }

    private static double[] ensure(double[] points, int length) {
        return length + 2 <= points.length ? points : Arrays.copyOf(points, points.length + 4);
    }

    /**
     * Traz para dentro do polígono um ponto que está fora, na direção do centro, que é a origem. Prende na borda do
     * minimapa os marcadores distantes.
     *
     * @return o ponto, ou o mesmo se já está dentro
     */
    double[] pullInside(double x, double y) {
        double scale = 1;
        for (int i = 0; i < this.size(); i++) {
            int next = (i + 1) % this.size();
            // Normal para fora da aresta, dada a ordem dos vértices.
            double normalX = this.y(i) - this.y(next);
            double normalY = this.x(next) - this.x(i);
            double edge = normalX * this.x(i) + normalY * this.y(i);
            double point = normalX * x + normalY * y;
            if (edge < 0) {
                edge = -edge;
                point = -point;
            }
            if (point > edge) {
                scale = Math.min(scale, edge / point);
            }
        }
        return new double[] {x * scale, y * scale};
    }
}
