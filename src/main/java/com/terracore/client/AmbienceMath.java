package com.terracore.client;

import com.terracore.season.Season;
import org.jspecify.annotations.Nullable;

/** O que se ouve em cada estação, horário e tempo, sem considerar paredes nem a config. */
final class AmbienceMath {
    /** Acima desta velocidade do vento, em blocos por tick, os bichos se calam. */
    private static final double SILENCING_WIND = 0.5;

    private AmbienceMath() {
    }

    /**
     * O lugar e o momento de quem ouve.
     *
     * @param season    estação em vigor, ou nulo onde não há estações
     * @param nightness 0 de dia e 1 de noite
     * @param rain      intensidade da chuva ou da neve, de 0 a 1
     * @param celsius   temperatura do ar
     * @param wind      velocidade do vento, em blocos por tick
     * @param insects   se há cigarras e grilos no bioma
     * @param birds     se há pássaros no bioma
     */
    record Scene(@Nullable Season season, double nightness, double rain, double celsius, double wind, boolean insects, boolean birds) {
    }

    /** Volume do som ao ar livre, de 0 a 1. */
    static double volume(AmbientTrack track, Scene scene) {
        double day = 1 - scene.nightness;
        double calm = (1 - ramp(scene.wind, 0, SILENCING_WIND)) * (1 - Math.clamp(scene.rain, 0, 1));
        return switch (track) {
            case CICADAS -> scene.season == Season.SUMMER && scene.insects ? 0.7 * day * calm * ramp(scene.celsius, 16, 24) : 0;
            case CRICKETS -> scene.season == Season.SUMMER && scene.insects ? 0.7 * scene.nightness * calm * ramp(scene.celsius, 8, 15) : 0;
            case BIRDS -> scene.season == Season.SPRING && scene.birds ? 0.8 * day * calm * ramp(scene.celsius, 0, 6) : 0;
            case ICE -> scene.season == Season.WINTER ? 1 - ramp(scene.celsius, -6, 0) : 0;
            case WIND -> Math.clamp(scene.wind * 0.75, 0, 1);
        };
    }

    /** O vento forte uiva mais agudo; os demais sons não mudam. */
    static float pitch(AmbientTrack track, double wind) {
        return track == AmbientTrack.WIND ? (float) Math.clamp(0.8 + 0.25 * wind, 0.8, 1.3) : 1;
    }

    /** Sobe de 0 a 1 entre os dois valores. */
    private static double ramp(double value, double from, double to) {
        return Math.clamp((value - from) / (to - from), 0, 1);
    }
}
