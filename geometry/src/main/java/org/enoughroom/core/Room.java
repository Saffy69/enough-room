package org.enoughroom.core;

import java.util.List;

/** One synthetic room. All geometry uses metres in an x-right, y-inward floor plane. */
public final class Room {
    public static final double WIDTH = 4.62;
    public static final double DEPTH = 3.72;
    public static final double TURN_X = 1.10;
    public static final double TURN_Y = 1.86;
    public static final double START_Y = -0.56;
    public static final double END_X = 2.18;
    public static final double APPROACH_END = 0.40;
    public static final double TURN_END = 0.72;
    public static final int MAX_SLIDE_CM = 72;
    public static final int DEMO_SLIDE_CM = 40;
    public static final int INITIAL_COMFORT_CM = 5;
    public static final double RAIL_X = 0.60;
    public static final double RAIL_Y = 0.80;

    public record Rect(String id, String label, double minX, double minY, double maxX, double maxY) {
        public Rect translate(double dx, double dy) {
            return new Rect(id, label, minX + dx, minY + dy, maxX + dx, maxY + dy);
        }
    }

    public record Pose(double x, double y, double angle) {}

    public enum Chair {
        MANUAL("Manual chair", 0.66, -0.35, 0.38, 0.27, 0.64),
        POWER("Power chair", 0.76, -0.48, 0.42, 0.31, 0.73);

        public final String label;
        public final double width, rear, front, footHalfWidth, toe;
        public final List<Rect> parts;
        public final double radius;

        Chair(String label, double width, double rear, double front, double footHalfWidth, double toe) {
            this.label = label;
            this.width = width;
            this.rear = rear;
            this.front = front;
            this.footHalfWidth = footHalfWidth;
            this.toe = toe;
            parts = List.of(
                    new Rect("base", "Chair base", -width / 2, rear, width / 2, front),
                    new Rect("footrest", "Footrest", -footHalfWidth, front, footHalfWidth, toe));
            radius = Math.max(Math.hypot(footHalfWidth, toe),
                    Math.hypot(width / 2, Math.max(-rear, front)));
        }

        public int lengthCm() { return (int) Math.round((toe - rear) * 100); }
        public int widthCm() { return (int) Math.round(width * 100); }
    }

    public static final Rect SIDEBOARD = new Rect("sideboard", "Sideboard", 1.47, 2.35, 2.66, 2.75);
    public static final Rect TABLE = new Rect("table", "Table", 2.99, 1.18, 4.04, 2.68);
    public static final List<Rect> FIXED = List.of(
            new Rect("left-jamb", "Left door jamb", 0, -0.10, 0.57, 0),
            new Rect("right-jamb", "Right door jamb", 1.63, -0.10, WIDTH, 0),
            new Rect("left-wall", "Left wall", -0.10, -0.10, 0, DEPTH),
            new Rect("right-wall", "Right wall", WIDTH, -0.10, WIDTH + 0.10, DEPTH),
            new Rect("back-wall", "Back wall", -0.10, DEPTH, WIDTH + 0.10, DEPTH + 0.10),
            TABLE);

    private Room() {}

    public static Rect sideboard(int slideCm) {
        if (slideCm < 0 || slideCm > MAX_SLIDE_CM) throw new IllegalArgumentException("Sideboard outside rail");
        // Unit-length diagonal rail into the open space toward the back wall.
        double distance = slideCm / 100.0;
        return SIDEBOARD.translate(distance * RAIL_X, distance * RAIL_Y);
    }

    public static Pose pose(double progress) {
        double t = Math.max(0, Math.min(1, progress));
        if (t <= APPROACH_END) {
            return new Pose(TURN_X, mix(START_Y, TURN_Y, t / APPROACH_END), 0);
        }
        if (t <= TURN_END) {
            return new Pose(TURN_X, TURN_Y, (t - APPROACH_END) / (TURN_END - APPROACH_END) * Math.PI / 2);
        }
        return new Pose(mix(TURN_X, END_X, (t - TURN_END) / (1 - TURN_END)), TURN_Y, Math.PI / 2);
    }

    public static double mix(double a, double b, double t) { return a + (b - a) * t; }
}
