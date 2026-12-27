package dev.glacierlabs.glaciertabletop.runtime.table;

import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SpriteTransformsTest {
    private final ScreenGeometry.Plane plane = ScreenGeometry.plane(new Vector(0, 0, 0), 0f, 3, 0, 4, 4);

    private Transformation place(Sprite sprite) {
        return SpriteTransforms.of(sprite, plane, 1f, 1f, sprite.roll(), 0f);
    }

    private static Vector3f apply(Transformation transform, Vector3f vertex) {
        Vector3f scaled = new Vector3f(vertex).mul(transform.getScale());
        transform.getRightRotation().transform(scaled);
        transform.getLeftRotation().transform(scaled);
        return scaled.add(transform.getTranslation());
    }

    @Test
    void quadCoversItsRectangle() {
        Transformation transform = place(Sprite.quad("q", 2, 2, 0.5, 0.5, 0, 0));
        Vector3f lowLeft = apply(transform, new Vector3f(SpriteTransforms.QUAD_LEFT, 0, 0));
        Vector3f highRight = apply(transform, new Vector3f(SpriteTransforms.QUAD_RIGHT, SpriteTransforms.QUAD_HEIGHT, 0));
        assertEquals(-0.25f, lowLeft.x, 1e-5);
        assertEquals(-0.25f, lowLeft.y, 1e-5);
        assertEquals(0.25f, highRight.x, 1e-5);
        assertEquals(0.25f, highRight.y, 1e-5);
    }

    @Test
    void rolledQuadKeepsItsCentre() {
        Transformation transform = place(Sprite.quad("q", 1, 3, 0.4, 0.2, 2, 0).withRoll(90f));
        Vector3f centre = apply(transform, new Vector3f((SpriteTransforms.QUAD_LEFT + SpriteTransforms.QUAD_RIGHT) / 2,
                SpriteTransforms.QUAD_HEIGHT / 2, 0));
        assertEquals(-1f, centre.x, 1e-5);
        assertEquals(-1f, centre.y, 1e-5);
        assertEquals(2 * ScreenGeometry.LAYER, centre.z, 1e-6);
    }

    @Test
    void textIsCentredOnItsPoint() {
        Transformation transform = place(Sprite.text("t", 2, 1, 0, "x", 2.0));
        Vector3f centre = apply(transform, new Vector3f(SpriteTransforms.TEXT_CENTRE_X, SpriteTransforms.TEXT_CENTRE_Y, 0));
        assertEquals(0f, centre.x, 1e-5);
        assertEquals(1f, centre.y, 1e-5);
    }

    @Test
    void liftComesForward() {
        Transformation flat = place(Sprite.text("t", 2, 1, 0, "x", 1.0));
        Transformation lifted = place(Sprite.text("t", 2, 1, 0, "x", 1.0).withEffect(Sprite.Effect.LIFT));
        assertEquals(flat.getTranslation().z + SpriteTransforms.LIFT_DEPTH, lifted.getTranslation().z, 1e-6);
    }

    @Test
    void olderClientsDrawTextOnePixelHigher() {
        assertEquals(SpriteTransforms.PIXEL, ClientVersion.textRise(767));
        assertEquals(0f, ClientVersion.textRise(768));
    }

    @Test
    void olderClientsGetTheSamePlaces() {
        float rise = ClientVersion.textRise(767);
        Transformation quad = SpriteTransforms.of(Sprite.quad("q", 2, 2, 0.5, 0.5, 0, 0), plane, 1f, 1f, 0f, rise);
        assertEquals(-0.25f, apply(quad, new Vector3f()).y, 1e-5);
        assertEquals(0.25f, apply(quad, new Vector3f(0, SpriteTransforms.QUAD_HEIGHT + rise, 0)).y, 1e-5);
        Transformation text = SpriteTransforms.of(Sprite.text("t", 2, 1, 0, "x", 2.0), plane, 1f, 1f, 0f, rise);
        assertEquals(1f, apply(text, new Vector3f(0, SpriteTransforms.TEXT_CENTRE_Y + rise, 0)).y, 1e-5);
    }
}
