package dev.glacierlabs.glaciertabletop.runtime.table;

public record Hotspot(int id, double x, double y, double width, double height) {
    public static final int RULES = -1;
    public static final int DRAW = -2;
    public static final int RESIGN = -3;
    public static final int REMATCH = -4;
    public static final int LEAVE = -5;
    public static final int CHOICE = -100;

    public boolean contains(double px, double py) {
        return px >= x && py >= y && px < x + width && py < y + height;
    }

    public double area() {
        return width * height;
    }

    public double centerX() {
        return x + width / 2;
    }

    public double centerY() {
        return y + height / 2;
    }
}
