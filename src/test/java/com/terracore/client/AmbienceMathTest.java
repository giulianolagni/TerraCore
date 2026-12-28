package com.terracore.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.climate.Wind;
import com.terracore.season.Season;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Qual som toca em cada estação, horário e tempo. */
class AmbienceMathTest {
    private static AmbienceMath.Scene scene(Season season, double nightness, double celsius) {
        return new AmbienceMath.Scene(season, nightness, 0, celsius, 0, true, true);
    }

    private static Set<AmbientTrack> heard(AmbienceMath.Scene scene) {
        Set<AmbientTrack> tracks = EnumSet.noneOf(AmbientTrack.class);
        for (AmbientTrack track : AmbientTrack.values()) {
            double volume = AmbienceMath.volume(track, scene);
            assertTrue(volume >= 0 && volume <= 1, track + ": " + volume);
            if (volume > 0) {
                tracks.add(track);
            }
        }
        return tracks;
    }

    @Test
    void eachSeasonHasItsSound() {
        assertEquals(Set.of(AmbientTrack.BIRDS), heard(scene(Season.SPRING, 0, 15)));
        assertEquals(Set.of(), heard(scene(Season.SPRING, 1, 10)));
        assertEquals(Set.of(AmbientTrack.CICADAS), heard(scene(Season.SUMMER, 0, 28)));
        assertEquals(Set.of(AmbientTrack.CRICKETS), heard(scene(Season.SUMMER, 1, 20)));
        assertEquals(Set.of(), heard(scene(Season.AUTUMN, 0, 15)));
        assertEquals(Set.of(AmbientTrack.ICE), heard(scene(Season.WINTER, 0, -8)));
        assertEquals(Set.of(), heard(scene(Season.WINTER, 0, 5)), "sem gelo não há estalos");
        assertEquals(Set.of(), heard(scene(null, 0, 25)), "sem estações");
    }

    @Test
    void duskBlendsCicadasIntoCrickets() {
        assertEquals(Set.of(AmbientTrack.CICADAS, AmbientTrack.CRICKETS), heard(scene(Season.SUMMER, 0.5, 26)));
    }

    @Test
    void rainWindAndBiomeSilenceTheWildlife() {
        assertEquals(Set.of(), heard(new AmbienceMath.Scene(Season.SPRING, 0, 1, 15, 0, true, true)));
        assertEquals(Set.of(), heard(new AmbienceMath.Scene(Season.SUMMER, 0, 0, 28, 0, false, true)));
        assertEquals(Set.of(), heard(new AmbienceMath.Scene(Season.SPRING, 0, 0, 15, 0, true, false)));
        assertEquals(Set.of(AmbientTrack.WIND), heard(new AmbienceMath.Scene(Season.SUMMER, 0, 0, 28, 0.9, true, true)));
    }

    /** O vendaval e a nevasca uivam; a calmaria não. */
    @Test
    void windFollowsItsSpeed() {
        double previous = -1;
        for (double speed : new double[]{0, 0.35, 0.55, 0.9}) {
            double volume = AmbienceMath.volume(AmbientTrack.WIND, new AmbienceMath.Scene(null, 0, 0, 0, speed, false, false));
            assertTrue(volume > previous, "a " + speed);
            assertTrue(AmbienceMath.pitch(AmbientTrack.WIND, speed) >= AmbienceMath.pitch(AmbientTrack.WIND, 0));
            previous = volume;
        }
        assertEquals(0, AmbienceMath.volume(AmbientTrack.WIND, scene(Season.AUTUMN, 0, 10)));
        assertEquals(1, AmbienceMath.pitch(AmbientTrack.BIRDS, new Wind(0, 2).speed()));
    }
}
