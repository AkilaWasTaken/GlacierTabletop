package dev.glacierlabs.glaciertabletop.runtime.table;

import org.bukkit.util.Vector;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScreenGeometryTest {
    private static final Vector EYE = new Vector(0, 64, 0);
    private final ScreenGeometry.Plane plane = ScreenGeometry.plane(EYE, 0f, 3.0, 0.0, 4.0, 4.0);

    private static List<Hotspot> grid() {
        List<Hotspot> cells = new ArrayList<>();
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                cells.add(new Hotspot(row * 8 + column, column * 0.5, row * 0.5, 0.5, 0.5));
            }
        }
        cells.add(new Hotspot(Hotspot.RESIGN, 3.9, 3.9, 0.1, 0.1));
        return cells;
    }

    @Test
    void screenSitsInFrontOfTheEye() {
        assertEquals(3.0, plane.center().getZ(), 1e-9);
        assertEquals(64.0, plane.center().getY(), 1e-9);
    }

    @Test
    void centreRayHitsTheCanvasCentre() {
        Optional<double[]> point = ScreenGeometry.canvasPoint(plane, EYE, new Vector(0, 0, 1));
        assertTrue(point.isPresent());
        assertEquals(2.0, point.get()[0], 1e-9);
        assertEquals(2.0, point.get()[1], 1e-9);
        assertEquals(36, ScreenGeometry.hotspotAt(plane, EYE, new Vector(0, 0, 1), grid()).getAsInt());
    }

    @Test
    void lookingLeftHitsTheLeftSide() {
        double[] point = ScreenGeometry.canvasPoint(plane, EYE, new Vector(0.3, 0, 1)).orElseThrow();
        assertTrue(point[0] < 2.0);
    }

    @Test
    void lookingUpHitsTheTop() {
        double[] point = ScreenGeometry.canvasPoint(plane, EYE, new Vector(0, 0.3, 1)).orElseThrow();
        assertTrue(point[1] < 2.0);
    }

    @Test
    void rayAwayFromPlaneHitsNothing() {
        assertFalse(ScreenGeometry.canvasPoint(plane, EYE, new Vector(0, 0, -1)).isPresent());
        assertFalse(ScreenGeometry.hotspotAt(plane, EYE, new Vector(0, 0, -1), grid()).isPresent());
    }

    @Test
    void pointOutsideTheCanvasHitsNothing() {
        assertFalse(ScreenGeometry.hotspotAt(plane, EYE, new Vector(0, 2, 1), grid()).isPresent());
    }

    @Test
    void edgeOfCellBelongsToOneCell() {
        List<Hotspot> cells = grid();
        int matches = 0;
        for (Hotspot cell : cells) {
            matches += cell.contains(0.5, 0.5) ? 1 : 0;
        }
        assertEquals(1, matches);
    }

    @Test
    void buttonsResolveToNegativeIds() {
        Vector look = new Vector(-1.95, -1.95, 3.0);
        OptionalInt hit = ScreenGeometry.hotspotAt(plane, EYE, look, grid());
        assertEquals(Hotspot.RESIGN, hit.getAsInt());
    }

    @Test
    void canvasMapsToLocalSpace() {
        Vector3f corner = ScreenGeometry.toLocal(plane, 0, 0, 0);
        assertEquals(-2.0f, corner.x, 1e-6);
        assertEquals(2.0f, corner.y, 1e-6);
        Vector3f layered = ScreenGeometry.toLocal(plane, 2, 2, 3);
        assertEquals(0f, layered.x, 1e-6);
        assertEquals(3 * ScreenGeometry.LAYER, layered.z, 1e-6);
    }

    @Test
    void yawTurnsTheScreen() {
        ScreenGeometry.Plane east = ScreenGeometry.plane(EYE, -90f, 3.0, 0.0, 4.0, 4.0);
        assertEquals(3.0, east.center().getX(), 1e-9);
        assertEquals(0.0, east.center().getZ(), 1e-9);
    }

    @Test
    void theScreenFitsTheWindowAboveTheHotbar() {
        double half = Theme.DISTANCE * Math.tan(Math.toRadians(35));
        double hud = 2 * half * 39 * 4 / 1080;
        assertTrue(Theme.WIDTH / 2 < half * 16 / 9 * 0.9);
        assertTrue(Theme.HEIGHT / 2 - Theme.DROP < half);
        assertTrue(Theme.HEIGHT / 2 + Theme.DROP < half - hud);
    }
}
