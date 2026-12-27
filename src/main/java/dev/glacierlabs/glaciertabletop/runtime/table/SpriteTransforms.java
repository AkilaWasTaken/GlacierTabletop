package dev.glacierlabs.glaciertabletop.runtime.table;

import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SpriteTransforms {
    public static final float PIXEL = 0.025f;
    public static final float QUAD_LEFT = -2 * PIXEL;
    public static final float QUAD_RIGHT = 3 * PIXEL;
    public static final float QUAD_HEIGHT = 10 * PIXEL;
    public static final float QUAD_WIDTH = QUAD_RIGHT - QUAD_LEFT;
    public static final float TEXT_CENTRE_X = 0.5f * PIXEL;
    public static final float TEXT_CENTRE_Y = 4.25f * PIXEL;
    public static final float GLYPH_CENTRE_Y = 5 * PIXEL;
    public static final float LETTER = 1.4f;
    public static final float LIFT_DEPTH = 0.03f;
    public static final float LIFT_GROW = 1.15f;
    private static final float TINY = 0.001f;

    private SpriteTransforms() {
    }

    public static Transformation of(Sprite sprite, ScreenGeometry.Plane plane, float growX, float growY, float roll,
                                    float textRise) {
        Vector3f point = ScreenGeometry.toLocal(plane, sprite.x(), sprite.y(), sprite.layer());
        float lift = 1f;
        if (sprite.effect() == Sprite.Effect.LIFT) {
            point.z += LIFT_DEPTH;
            lift = LIFT_GROW;
        }
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.toRadians(roll));
        Vector3f scale;
        Vector3f centre;
        switch (sprite.kind()) {
            case QUAD -> {
                float height = QUAD_HEIGHT + textRise;
                scale = new Vector3f(safe((float) (sprite.width() / QUAD_WIDTH) * growX * lift),
                        safe((float) (sprite.height() / height) * growY * lift), 1f);
                centre = new Vector3f((QUAD_LEFT + QUAD_RIGHT) / 2 * scale.x, height / 2 * scale.y, 0);
            }
            case TEXT, GLYPH -> {
                boolean letters = sprite.kind() == Sprite.Kind.TEXT;
                float size = (float) sprite.scale() * lift * (letters ? LETTER : 1f);
                scale = new Vector3f(safe(size * growX), safe(size * growY), 1f);
                centre = new Vector3f(TEXT_CENTRE_X * scale.x,
                        ((letters ? TEXT_CENTRE_Y : GLYPH_CENTRE_Y) + textRise) * scale.y, 0);
            }
            default -> {
                float size = (float) sprite.scale() * lift;
                scale = new Vector3f(safe(size * growX), safe(size * growY), safe(size * Math.min(growX, growY)));
                centre = new Vector3f();
            }
        }
        Vector3f translation = point.sub(rotation.transform(new Vector3f(centre)));
        return new Transformation(translation, rotation, scale, new Quaternionf());
    }

    private static float safe(float value) {
        return Math.abs(value) < TINY ? TINY : value;
    }
}
