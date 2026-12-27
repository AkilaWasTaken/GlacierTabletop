package dev.glacierlabs.glaciertabletop.runtime.table;

import org.bukkit.util.Vector;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

public final class ScreenGeometry {
    public static final float LAYER = 0.004f;

    private ScreenGeometry() {
    }

    public record Plane(Vector center, Vector forward, Vector right, double width, double height, float yaw) {
    }

    public static Plane plane(Vector eye, float yaw, double distance, double drop, double width, double height) {
        double radians = Math.toRadians(yaw);
        Vector forward = new Vector(-Math.sin(radians), 0, Math.cos(radians));
        Vector right = new Vector(-forward.getZ(), 0, forward.getX());
        Vector center = eye.clone().add(forward.clone().multiply(distance)).subtract(new Vector(0, drop, 0));
        return new Plane(center, forward, right, width, height, yaw);
    }

    public static Optional<double[]> canvasPoint(Plane plane, Vector eye, Vector look) {
        if (look.lengthSquared() < 1e-12) {
            return Optional.empty();
        }
        Vector direction = look.clone().normalize();
        double facing = direction.dot(plane.forward());
        if (facing <= 1e-6) {
            return Optional.empty();
        }
        double distance = plane.center().clone().subtract(eye).dot(plane.forward()) / facing;
        if (distance <= 0) {
            return Optional.empty();
        }
        Vector relative = eye.clone().add(direction.multiply(distance)).subtract(plane.center());
        double x = relative.dot(plane.right()) + plane.width() / 2;
        double y = plane.height() / 2 - relative.getY();
        return Optional.of(new double[]{x, y});
    }

    public static OptionalInt hotspotAt(Plane plane, Vector eye, Vector look, List<Hotspot> hotspots) {
        Optional<double[]> point = canvasPoint(plane, eye, look);
        if (point.isEmpty()) {
            return OptionalInt.empty();
        }
        double[] at = point.get();
        Hotspot best = null;
        for (Hotspot hotspot : hotspots) {
            if (hotspot.contains(at[0], at[1]) && (best == null || hotspot.area() < best.area())) {
                best = hotspot;
            }
        }
        return best == null ? OptionalInt.empty() : OptionalInt.of(best.id());
    }

    public static Vector3f toLocal(Plane plane, double x, double y, int layer) {
        return new Vector3f((float) (x - plane.width() / 2), (float) (plane.height() / 2 - y), layer * LAYER);
    }
}
