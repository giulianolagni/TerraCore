package com.terracore.atlas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.core.Landmarks;
import com.terracore.core.Landmarks.Landmark;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WaypointStoreTest {
    private static final UUID OWNER = new UUID(1, 2);

    @TempDir
    private Path folder;
    private Path file;
    private WaypointStore store;

    @BeforeEach
    void open() {
        this.file = this.folder.resolve("world").resolve("waypoints.json");
        this.store = WaypointStore.load(this.file);
    }

    private static GlobalPos at(int x, int z) {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, z));
    }

    private static Landmark tent(UUID id, int x) {
        return new Landmark(id, OWNER, Landmarks.Kind.TENT, at(x, 0));
    }

    @Test
    void createsEditsHidesAndDeletes() {
        Waypoint base = Waypoint.custom("Base", WaypointIcon.HOME, 0x5FB85A, at(10, 20));
        Waypoint nether = Waypoint.custom("", WaypointIcon.DANGER, 0xFF0000, GlobalPos.of(Level.NETHER, BlockPos.ZERO));
        this.store.put(base);
        this.store.put(nether);
        Waypoint edited = new Waypoint(base.id(), base.kind(), "Casa", WaypointIcon.FORGE, 0x112233, at(11, 21), false);
        this.store.put(edited);
        assertEquals(List.of(edited, nether), this.store.all(), "editar mantém o lugar na lista");
        assertEquals(this.store.all(), WaypointStore.load(this.file).all(), "tudo volta do arquivo");

        assertTrue(this.store.remove(base.id()));
        assertFalse(this.store.remove(base.id()));
        assertEquals(List.of(nether), WaypointStore.load(this.file).all());
    }

    @Test
    void brokenFileIsSetAside() throws IOException {
        Files.createDirectories(this.file.getParent());
        Files.writeString(this.file, "{\"waypoints\": [");
        assertEquals(List.of(), WaypointStore.load(this.file).all());
        assertTrue(Files.exists(this.file.resolveSibling("waypoints.json.corrupt")), "o jogador ainda pode consertá-lo");
    }

    @Test
    void onlyTheLastDeathIsMarked() {
        assertTrue(this.store.recordDeath(at(0, 0), true));
        assertFalse(this.store.recordDeath(at(2, 1), false), "o servidor informou a mesma morte, um pouco ao lado");
        assertTrue(this.store.recordDeath(at(100, 0), true));
        assertEquals(List.of(at(100, 0)), this.store.all().stream().map(Waypoint::location).toList());
        assertFalse(this.store.recordDeath(at(0, 0), false), "uma morte antiga não toma o lugar da nova");
        assertEquals(at(100, 0), this.store.lastDeath().orElseThrow().location());
    }

    @Test
    void settledDeathDoesNotComeBack() {
        this.store.recordDeath(at(0, 0), true);
        this.store.remove(this.store.lastDeath().orElseThrow().id());
        WaypointStore reopened = WaypointStore.load(this.file);
        assertFalse(reopened.recordDeath(at(0, 0), false), "o login repete a última morte");
        assertTrue(reopened.recordDeath(at(0, 0), true), "morrer de novo no mesmo lugar conta");
    }

    @Test
    void tentAppearsOnceAndLeavesWithIt() {
        UUID id = new UUID(5, 5);
        this.store.syncLandmarks(List.of(tent(id, 0)));
        this.store.syncLandmarks(List.of(tent(id, 0)));
        assertEquals(1, this.store.all().size(), "a mesma tenda, sincronizada duas vezes");
        assertEquals(WaypointIcon.CAMP, this.store.all().getFirst().icon());
        this.store.syncLandmarks(List.of());
        assertEquals(List.of(), this.store.all());
    }

    @Test
    void landmarksKeepWhatThePlayerChanged() {
        UUID id = new UUID(5, 5);
        this.store.syncLandmarks(List.of(tent(id, 0)));
        Waypoint tent = this.store.all().getFirst();
        this.store.put(new Waypoint(id, tent.kind(), "Pico Norte", WaypointIcon.STAR, 0xABCDEF, tent.location(), false));
        this.store.syncLandmarks(List.of(tent(id, 30)));
        assertEquals(new Waypoint(id, tent.kind(), "Pico Norte", WaypointIcon.STAR, 0xABCDEF, at(30, 0), false), this.store.all().getFirst());
    }

    @Test
    void dismissedLandmarkStaysAwayUntilItIsPitchedAgain() {
        UUID id = new UUID(5, 5);
        this.store.syncLandmarks(List.of(tent(id, 0)));
        this.store.remove(id);
        WaypointStore reopened = WaypointStore.load(this.file);
        reopened.syncLandmarks(List.of(tent(id, 0)));
        assertEquals(List.of(), reopened.all());
        reopened.syncLandmarks(List.of());
        reopened.syncLandmarks(List.of(tent(id, 0)));
        assertEquals(1, reopened.all().size());
    }

    @Test
    void sharedWaypointIsSavedOnce() {
        WaypointShare share = new WaypointShare("Mina funda", WaypointIcon.MINE, 0x9098A8, at(7, 8));
        assertTrue(this.store.addShared(share));
        assertFalse(this.store.addShared(share));
        assertEquals(1, this.store.all().size());
    }
}
