package com.terracore.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.mojang.serialization.JsonOps;
import com.terracore.core.Landmarks.Kind;
import com.terracore.core.Landmarks.Landmark;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class LandmarksTest {
    private static final UUID ANA = new UUID(1, 1);
    private static final UUID BIA = new UUID(2, 2);
    private static final UUID SLED = new UUID(9, 9);

    private static GlobalPos at(int x) {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, 0));
    }

    @Test
    void landmarkBelongsToTheLastOwner() {
        Landmarks landmarks = new Landmarks();
        landmarks.put(new Landmark(SLED, ANA, Kind.SLED, at(0)));
        assertEquals(Set.of(ANA), landmarks.drainChanges());
        assertEquals(Set.of(), landmarks.drainChanges(), "cada mudança é avisada uma vez");
        landmarks.put(new Landmark(SLED, BIA, Kind.SLED, at(5)));
        assertEquals(Set.of(ANA, BIA), landmarks.drainChanges(), "quem o perdeu também precisa saber");
        assertEquals(List.of(), landmarks.of(ANA));
        assertEquals(1, landmarks.of(BIA).size());
    }

    @Test
    void movingKeepsTheOwnerAndIgnoresTheUnknown() {
        Landmarks landmarks = new Landmarks();
        landmarks.move(SLED, at(3));
        assertEquals(Set.of(), landmarks.drainChanges());
        landmarks.put(new Landmark(SLED, ANA, Kind.SLED, at(0)));
        landmarks.move(SLED, at(3));
        assertEquals(List.of(new Landmark(SLED, ANA, Kind.SLED, at(3))), landmarks.of(ANA));
        landmarks.drainChanges();
        landmarks.move(SLED, at(3));
        assertEquals(Set.of(), landmarks.drainChanges(), "parado, nada a avisar");
        landmarks.remove(SLED);
        landmarks.remove(SLED);
        assertEquals(List.of(), landmarks.of(ANA));
    }

    @Test
    void savedDataRoundTrips() {
        Landmarks landmarks = new Landmarks();
        landmarks.put(new Landmark(Landmarks.idAt(at(4)), ANA, Kind.TENT, at(4)));
        var json = Landmarks.CODEC.encodeStart(JsonOps.INSTANCE, landmarks).getOrThrow();
        Landmarks loaded = Landmarks.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(landmarks.worldId(), loaded.worldId());
        assertEquals(landmarks.of(ANA), loaded.of(ANA));
        assertNotEquals(landmarks.worldId(), new Landmarks().worldId());
    }

    @Test
    void tentIsIdentifiedByItsPlace() {
        assertEquals(Landmarks.idAt(at(4)), Landmarks.idAt(at(4)));
        assertNotEquals(Landmarks.idAt(at(4)), Landmarks.idAt(at(5)));
        assertNotEquals(Landmarks.idAt(at(4)), Landmarks.idAt(GlobalPos.of(Level.NETHER, at(4).pos())));
    }
}
