package org.enoughroom.core;

import java.util.List;

import org.enoughroom.core.Clearance.Verdict;
import org.enoughroom.core.Room.Chair;
import org.enoughroom.core.Room.Pose;
import org.enoughroom.core.Room.Rect;

/** Runnable with a plain Java 17 JDK. */
public final class ClearanceTest {
    private static int checks;

    public static void main(String[] args) throws java.io.IOException {
        routeAndRail();
        for (var chair : Chair.values()) {
            originalCollision(chair);
            movedLayout(chair);
            verifyBound(chair);
            verifyPlanner(chair);
        }
        System.out.printf("PASS — %d checks across both chair profiles and all 73 sideboard positions.%n", checks);
    }

    private static void routeAndRail() {
        close(Room.pose(-1).y(), Room.START_Y, 1e-12, "route clamps at start");
        close(Room.pose(2).x(), Room.END_X, 1e-12, "route clamps at end");
        close(Room.pose(Room.APPROACH_END).angle(), 0, 1e-12, "straight approach");
        close(Room.pose(Room.TURN_END).angle(), Math.PI / 2, 1e-12, "turn is 90 degrees");
        close(Room.pose(0.56).x(), Room.TURN_X, 1e-12, "fixed pivot x");
        close(Room.pose(0.56).y(), Room.TURN_Y, 1e-12, "fixed pivot y");
        var r = Room.sideboard(Room.DEMO_SLIDE_CM);
        close(r.minX() - Room.SIDEBOARD.minX(), .24, 1e-12, "40 cm slide x");
        close(r.minY() - Room.SIDEBOARD.minY(), .32, 1e-12, "40 cm slide y");
        throwsOutsideRail(-1);
        throwsOutsideRail(Room.MAX_SLIDE_CM + 1);
        for (int i = 0; i <= Room.MAX_SLIDE_CM; i++) {
            Rect cabinet = Room.sideboard(i), table = Room.TABLE;
            check(cabinet.minX() >= 0 && cabinet.maxX() <= Room.WIDTH
                    && cabinet.minY() >= 0 && cabinet.maxY() <= Room.DEPTH, "rail stays inside room");
            check(cabinet.maxX() <= table.minX() || cabinet.minY() >= table.maxY(), "rail avoids table");
        }
        List<Clearance.Point> rotated = Clearance.corners(Chair.MANUAL.parts.get(1),
                new Pose(0, 0, Math.PI / 2));
        close(rotated.get(2).x(), Chair.MANUAL.toe, 1e-12, "right turn points footrest along +x");
        close(rotated.get(2).y(), -Chair.MANUAL.footHalfWidth, 1e-12, "right turn sweeps footrest edge");
    }

    private static void originalCollision(Chair chair) {
        // Checking only the approach and departure (even the full list of phase boundaries)
        // would incorrectly mark the original layout clear.
        for (double boundary : new double[]{0, Room.APPROACH_END, Room.TURN_END, 1}) {
            check(Clearance.at(chair, 0, boundary).metres() > 0, chair + " clear at " + boundary);
        }
        double thresholdCrossing = Room.APPROACH_END * -Room.START_Y / (Room.TURN_Y - Room.START_Y);
        close(Clearance.at(chair, 0, thresholdCrossing).metres(), (1.06 - chair.width) / 2, 1e-9,
                chair + " clear through doorway");
        var report = Clearance.along(chair, 0);
        check(report.atMargin(0) == Verdict.BLOCKED, chair + " continuous analysis catches the hit");
        var hit = report.firstContact();
        check(hit != null && hit.partId().equals("footrest") && hit.obstacleId().equals("sideboard"),
                chair + " correct contact pair");
        check(hit.progress() > Room.APPROACH_END && hit.progress() < Room.TURN_END, chair + " hits during rotation");
        close(hit.progress(), chair == Chair.MANUAL ? 0.4331091176 : 0.4170673600, 1e-7,
                chair + " first contact progress");
        check(Clearance.at(chair, 0, hit.progress() - .00001).metres() > 0, chair + " clear just before");
        check(Clearance.at(chair, 0, hit.progress() + .00001).metres() < 0, chair + " overlap just after");
        Pose impact = Room.pose(hit.progress());
        double toeY = impact.y() - chair.footHalfWidth * Math.sin(impact.angle())
                + chair.toe * Math.cos(impact.angle());
        close(hit.point().x(), Room.SIDEBOARD.minX(), 1e-6, chair + " hits the near edge of the sideboard");
        close(hit.point().y(), toeY, 1e-6, chair + " witness agrees with the leading footrest corner");
        check(hit.point().y() >= Room.SIDEBOARD.minY() && hit.point().y() <= Room.SIDEBOARD.maxY(),
                chair + " contact lies on the finite sideboard edge");
        System.out.printf("%s, original: %s contacts %s at %.3f%% (%.3f m, %.3f m).%n",
                chair.label, hit.part(), hit.obstacle(), 100 * hit.progress(), hit.point().x(), hit.point().y());
    }

    private static void movedLayout(Chair chair) {
        var report = Clearance.along(chair, Room.DEMO_SLIDE_CM);
        int expected = chair == Chair.MANUAL ? 16 : 7;
        check(report.firstContact() == null, chair + " replays uninterrupted");
        check(report.atMargin(Room.INITIAL_COMFORT_CM) == Verdict.CLEAR, chair + " clears default margin");
        check(report.guaranteedCm() == expected, chair + " rounded-down clearance");
        check(report.atMargin(expected) == Verdict.CLEAR, chair + " meets rounded-down margin");
        check(report.atMargin(expected + 1) == Verdict.TIGHT, chair + " reports tight without collision");
        System.out.printf("%s, 40 cm slide: at least %d cm modeled clearance.%n", chair.label, expected);
    }

    private static void verifyPlanner(Chair chair) throws java.io.IOException {
        RailStudy study = RailStudy.compute(chair);
        var bytes = new java.io.ByteArrayOutputStream();
        study.write(new java.io.DataOutputStream(bytes));
        var cached = RailStudy.read(new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray())));
        for (int i = 0; i <= Room.MAX_SLIDE_CM; i++) {
            var r = study.at(i);
            check(cached.at(i).equals(r), "lossless Android report " + i);
            if (r.firstContact() == null) {
                var from = Clearance.onChair(chair, r);
                var to = r.closest().onObstacle();
                close(Math.hypot(from.x() - to.x(), from.y() - to.y()), r.sampledMinimum(), 1e-9,
                        "ruler measures the closest sampled gap");
            }
        }
        for (int margin = 0; margin <= 25; margin++) {
            var plan = cached.plan(margin);
            check(plan.slideCm() >= 0, "example always has separated positions");
            check(plan.meetsMargin() == (study.at(plan.slideCm()).atMargin(margin) == Verdict.CLEAR), "honest result");
            for (int i = 0; i <= Room.MAX_SLIDE_CM; i++) {
                if (i < plan.slideCm() || !plan.meetsMargin()) {
                    check(study.at(i).atMargin(margin) != Verdict.CLEAR, "no skipped solution");
                }
                if (!plan.meetsMargin()) {
                    check(study.at(i).lowerBound() <= study.at(plan.slideCm()).lowerBound(), "best possible bound");
                }
            }
        }
        check(cached.plan(5).slideCm() == (chair == Chair.MANUAL ? 14 : 24), "minimum default move");
        check(cached.plan(25).obstacle().equals("Table") && !cached.plan(25).meetsMargin(), "table limits clearance");
    }

    private static void verifyBound(Chair chair) {
        var seen = java.util.EnumSet.noneOf(Verdict.class);
        for (int slide = 0; slide <= Room.MAX_SLIDE_CM; slide++) {
            var report = Clearance.along(chair, slide);
            int margin = Room.INITIAL_COMFORT_CM;
            seen.add(report.atMargin(margin));
            check(report.lowerBound() <= report.sampledMinimum(), chair + " lower bound <= sample minimum");
            // Midpoints of an independent, finer uniform grid. It does not share the phase samples.
            for (int i = 0; i < 2303; i++) {
                var reading = Clearance.at(chair, slide, (i + .5) / 2303.0);
                if (report.lowerBound() > 0) {
                    check(report.lowerBound() <= reading.metres() + 1e-10,
                            chair + " bound at slide " + slide + ", sample " + i);
                }
                if (report.firstContact() == null && reading.metres() < 0) {
                    check(report.atMargin(margin) == Verdict.UNCERTAIN, chair + " unresolved hit vetoes clearance");
                }
            }
        }
        for (var verdict : List.of(Verdict.BLOCKED, Verdict.TIGHT, Verdict.CLEAR)) {
            check(seen.contains(verdict), chair + " includes " + verdict + " on the rail");
        }
        var ambiguous = new Clearance.Report(.001, -.001, .5, Clearance.at(chair, 0, .5), null);
        check(ambiguous.atMargin(0) == Verdict.UNCERTAIN, chair + " unresolved interval vetoes clearance");
    }

    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }

    private static void close(double actual, double expected, double tolerance, String message) {
        check(Math.abs(actual - expected) <= tolerance, message + " (got " + actual + ", expected " + expected + ")");
    }

    private static void throwsOutsideRail(int slide) {
        try {
            Room.sideboard(slide);
            throw new AssertionError("Expected rejection at move " + slide);
        } catch (IllegalArgumentException expected) {
            checks++;
        }
    }
}
