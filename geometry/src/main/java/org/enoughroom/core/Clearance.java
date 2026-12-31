package org.enoughroom.core;

import java.util.ArrayList;
import java.util.List;

import org.enoughroom.core.Room.Chair;
import org.enoughroom.core.Room.Pose;
import org.enoughroom.core.Room.Rect;

/** Deterministic collision and clearance for the modeled footprint, independent of the renderer. */
public final class Clearance {
    public static final double EPS = 1e-9;
    private static final int STEPS_PER_PHASE = 512;

    public record Point(double x, double y) {
        Point subtract(Point p) { return new Point(x - p.x, y - p.y); }
        Point add(Point p) { return new Point(x + p.x, y + p.y); }
        Point scale(double t) { return new Point(x * t, y * t); }
        double dot(Point p) { return x * p.x + y * p.y; }
    }

    /** Signed: positive separation, zero touch, negative minimum translation magnitude. */
    public record Reading(double metres, String partId, String part, String obstacleId,
                          String obstacle, Point onObstacle) {}

    public record Event(double progress, String partId, String part, String obstacleId,
                        String obstacle, Point point) {}

    public enum Verdict { BLOCKED, UNCERTAIN, TIGHT, CLEAR }

    public record Report(double sampledMinimum, double lowerBound, double closestAt,
                         Reading closest, Event firstContact) {
        public Verdict atMargin(int marginCm) {
            if (firstContact != null) return Verdict.BLOCKED;
            if (lowerBound <= EPS) return Verdict.UNCERTAIN;
            return lowerBound + EPS >= marginCm / 100.0 ? Verdict.CLEAR : Verdict.TIGHT;
        }
        /** Rounds down using the continuous lower bound, to avoid overstating fit. */
        public int guaranteedCm() { return Math.max(0, (int) Math.floor((lowerBound + EPS) * 100)); }
    }

    private record Box(Point centre, Point u, Point v, double hu, double hv, Point[] corners) {}
    private record Obstacle(Rect rect, Box bounds) {}
    private record Pair(double distance2, Point onObstacle) {}
    private record Sample(double t, Reading reading) {}

    private Clearance() {}

    public static List<Point> corners(Rect part, Pose pose) {
        return List.of(chairBox(part, pose).corners);
    }

    /** Chair endpoint of the shortest segment to the reported obstacle witness. */
    public static Point onChair(Chair chair, Report report) {
        Reading r = report.closest;
        for (Rect part : chair.parts) {
            if (!part.id().equals(r.partId)) continue;
            Box b = chairBox(part, Room.pose(report.closestAt));
            Point d = r.onObstacle.subtract(b.centre);
            return b.centre.add(b.u.scale(Math.max(-b.hu, Math.min(b.hu, d.dot(b.u)))))
                    .add(b.v.scale(Math.max(-b.hv, Math.min(b.hv, d.dot(b.v)))));
        }
        throw new IllegalArgumentException("Unknown chair part");
    }

    public static Reading at(Chair chair, int slideCm, double progress) {
        return at(chair, obstacles(slideCm), Room.pose(progress));
    }

    public static Report along(Chair chair, int slideCm) {
        List<Obstacle> obstacles = obstacles(slideCm);
        double[] breaks = {0, Room.APPROACH_END, Room.TURN_END, 1};
        Sample previous = sample(chair, obstacles, 0);
        Sample minimum = previous;
        Event contact = previous.reading.metres <= EPS ? event(previous) : null;
        double lower = previous.reading.metres;
        for (int phase = 0; phase < breaks.length - 1; phase++) {
            double a = breaks[phase], b = breaks[phase + 1];
            Pose start = Room.pose(a), end = Room.pose(b);
            double maxPointTravel = (Math.hypot(end.x() - start.x(), end.y() - start.y())
                    + chair.radius * Math.abs(end.angle() - start.angle())) / STEPS_PER_PHASE;
            for (int i = 1; i <= STEPS_PER_PHASE; i++) {
                Sample current = sample(chair, obstacles, Room.mix(a, b, (double) i / STEPS_PER_PHASE));
                if (current.reading.metres < minimum.reading.metres) minimum = current;
                // For separated polygons, each point can move by at most this interval's
                // travel. A point in time is at most half an interval from a sampled end.
                // Non-positive bounds are used only to withhold an assurance of clearance.
                lower = Math.min(lower, Math.min(previous.reading.metres, current.reading.metres) - maxPointTravel / 2);
                if (contact == null && current.reading.metres <= EPS) {
                    contact = refine(chair, obstacles, previous, current);
                }
                previous = current;
            }
        }
        return new Report(minimum.reading.metres, lower, minimum.t, minimum.reading, contact);
    }

    private static Event refine(Chair chair, List<Obstacle> obstacles, Sample a, Sample b) {
        for (int i = 0; i < 22; i++) {
            Sample half = sample(chair, obstacles, (a.t + b.t) / 2);
            if (half.reading.metres <= EPS) b = half;
            else a = half;
        }
        // The last separated pose has an unambiguous nearest point on the struck object.
        Reading hit = b.reading;
        Point witness = a.reading.obstacleId.equals(hit.obstacleId)
                && a.reading.partId.equals(hit.partId) ? a.reading.onObstacle : hit.onObstacle;
        return new Event(b.t, hit.partId, hit.part, hit.obstacleId, hit.obstacle, witness);
    }

    private static Event event(Sample sample) {
        Reading hit = sample.reading;
        return new Event(sample.t, hit.partId, hit.part, hit.obstacleId, hit.obstacle, hit.onObstacle);
    }

    private static Sample sample(Chair chair, List<Obstacle> obstacles, double progress) {
        return new Sample(progress, at(chair, obstacles, Room.pose(progress)));
    }

    private static List<Obstacle> obstacles(int slideCm) {
        var list = new ArrayList<Obstacle>();
        for (Rect r : Room.FIXED) list.add(new Obstacle(r, staticBox(r)));
        Rect cabinet = Room.sideboard(slideCm);
        list.add(new Obstacle(cabinet, staticBox(cabinet)));
        return list;
    }

    private static Reading at(Chair chair, List<Obstacle> obstacles, Pose pose) {
        double best = Double.POSITIVE_INFINITY;
        Rect bestPart = null;
        Obstacle bestObstacle = null;
        Box bestChair = null;
        for (Rect part : chair.parts) {
            Box moving = chairBox(part, pose);
            for (Obstacle obstacle : obstacles) {
                Box fixed = obstacle.bounds;
                double projectedGap = separation(moving, fixed);
                if (projectedGap >= best) continue; // lower bound on Euclidean separation
                double d = projectedGap > EPS ? Math.sqrt(closest(moving, fixed).distance2) : projectedGap;
                if (d < best) {
                    best = d;
                    bestPart = part;
                    bestObstacle = obstacle;
                    bestChair = moving;
                }
            }
        }
        return new Reading(best, bestPart.id(), bestPart.label(), bestObstacle.rect.id(),
                bestObstacle.rect.label(), closest(bestChair, bestObstacle.bounds).onObstacle);
    }

    private static Box staticBox(Rect rect) { return chairBox(rect, new Pose(0, 0, 0)); }

    private static Box chairBox(Rect rect, Pose pose) {
        var u = new Point(Math.cos(pose.angle()), -Math.sin(pose.angle()));
        var v = new Point(Math.sin(pose.angle()), Math.cos(pose.angle()));
        double hu = (rect.maxX() - rect.minX()) / 2, hv = (rect.maxY() - rect.minY()) / 2;
        Point c = new Point(pose.x(), pose.y())
                .add(u.scale(rect.minX() + hu)).add(v.scale(rect.minY() + hv));
        Point x = u.scale(hu), y = v.scale(hv);
        return new Box(c, u, v, hu, hv,
                new Point[]{c.subtract(x).subtract(y), c.add(x).subtract(y),
                        c.add(x).add(y), c.subtract(x).add(y)});
    }

    private static double separation(Box a, Box b) {
        Point d = a.centre.subtract(b.centre);
        return Math.max(Math.max(gap(a, b, d, a.u), gap(a, b, d, a.v)),
                        Math.max(gap(a, b, d, b.u), gap(a, b, d, b.v)));
    }

    private static double gap(Box a, Box b, Point d, Point axis) {
        return Math.abs(d.dot(axis))
                - (a.hu * Math.abs(a.u.dot(axis)) + a.hv * Math.abs(a.v.dot(axis)))
                - (b.hu * Math.abs(b.u.dot(axis)) + b.hv * Math.abs(b.v.dot(axis)));
    }

    /** Minimum distance between polygon boundaries, exact for separated convex rectangles. */
    private static Pair closest(Box moving, Box fixed) {
        double best = Double.POSITIVE_INFINITY;
        Point witness = fixed.corners[0];
        for (int i = 0; i < 4; i++) {
            Point movingVertex = moving.corners[i], fixedVertex = fixed.corners[i];
            Point fixedStart = fixed.corners[i], fixedEnd = fixed.corners[(i + 1) % 4];
            Point movingStart = moving.corners[i], movingEnd = moving.corners[(i + 1) % 4];
            for (int j = 0; j < 4; j++) {
                movingVertex = moving.corners[j];
                Point onFixed = project(movingVertex, fixedStart, fixedEnd);
                Point delta = movingVertex.subtract(onFixed);
                double d = delta.dot(delta);
                if (d < best) { best = d; witness = onFixed; }
                fixedVertex = fixed.corners[j];
                Point onMoving = project(fixedVertex, movingStart, movingEnd);
                delta = fixedVertex.subtract(onMoving);
                d = delta.dot(delta);
                if (d < best) { best = d; witness = fixedVertex; }
            }
        }
        return new Pair(best, witness);
    }

    private static Point project(Point p, Point a, Point b) {
        Point d = b.subtract(a);
        double t = Math.max(0, Math.min(1, p.subtract(a).dot(d) / d.dot(d)));
        return a.add(d.scale(t));
    }
}
