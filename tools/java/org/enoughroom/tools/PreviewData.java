package org.enoughroom.tools;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.enoughroom.core.RailStudy;
import org.enoughroom.core.Clearance;
import org.enoughroom.core.Room;
import org.enoughroom.core.Room.Rect;

/** Serializes the app's example geometry and analysis for the offline browser preview. */
public final class PreviewData {
    public static void main(String[] args) {
        String chairs = Stream.of(Room.Chair.values()).map(PreviewData::chair).collect(Collectors.joining(","));
        Rect last = Room.sideboard(Room.MAX_SLIDE_CM);
        System.out.printf(Locale.ROOT,
                "{\"width\":%.3f,\"depth\":%.3f,\"approach\":%.2f,\"turnEnd\":%.2f,"
                        + "\"comfort\":%d,\"demoSlide\":%d,\"railCm\":%d,\"railDx\":%.4f,\"railDy\":%.4f,"
                        + "\"route\":%s,\"fixtures\":%s,\"sideboard\":%s,\"chairs\":[%s]}%n",
                Room.WIDTH, Room.DEPTH, Room.APPROACH_END, Room.TURN_END, Room.INITIAL_COMFORT_CM,
                Room.DEMO_SLIDE_CM, Room.MAX_SLIDE_CM,
                last.minX() - Room.SIDEBOARD.minX(), last.minY() - Room.SIDEBOARD.minY(),
                poses(), rects(Room.FIXED), rect(Room.SIDEBOARD), chairs);
    }

    private static String poses() {
        return Stream.of(0.0, Room.APPROACH_END, Room.TURN_END, 1.0).map(Room::pose)
                .map(p -> String.format(Locale.ROOT, "[%.4f,%.4f,%.12f]", p.x(), p.y(), p.angle()))
                .collect(Collectors.joining(",", "[", "]"));
    }

    private static String chair(Room.Chair chair) {
        RailStudy study = RailStudy.compute(chair);
        StringBuilder reports = new StringBuilder();
        for (int i = 0; i <= Room.MAX_SLIDE_CM; i++) {
            if (i > 0) reports.append(',');
            var r = study.at(i);
            var contact = r.firstContact();
            var point = contact != null ? contact.point() : r.closest().onObstacle();
            var endpoint = contact != null ? point : Clearance.onChair(chair, r);
            reports.append(String.format(Locale.ROOT, "[%d,%.12f,%.10f,%.7f,%.7f,%s,%s,%.7f,%.7f]",
                    r.guaranteedCm(), r.lowerBound(), contact != null ? contact.progress() : r.closestAt(),
                    point.x(), point.y(), contact != null ? quote(contact.part()) : "null",
                    quote(contact != null ? contact.obstacle() : r.closest().obstacle()), endpoint.x(), endpoint.y()));
        }
        StringBuilder plans = new StringBuilder();
        for (int margin = 0; margin <= 25; margin++) {
            if (margin > 0) plans.append(',');
            var plan = study.plan(margin);
            plans.append(String.format(Locale.ROOT,
                    "{\"slide\":%d,\"fits\":%b,\"cm\":%d,\"obstacle\":%s}",
                    plan.slideCm(), plan.meetsMargin(), plan.verifiedCm(), quote(plan.obstacle())));
        }
        return String.format(Locale.ROOT, "{\"label\":%s,\"width\":%d,\"length\":%d,\"parts\":%s,\"reports\":[%s],\"plans\":[%s]}",
                quote(chair.label), chair.widthCm(), chair.lengthCm(), rects(chair.parts), reports, plans);
    }

    private static String rects(List<Rect> rects) {
        return rects.stream().map(PreviewData::rect).collect(Collectors.joining(",", "[", "]"));
    }

    private static String rect(Rect r) {
        return String.format(Locale.ROOT, "[%s,%s,%.3f,%.3f,%.3f,%.3f]",
                quote(r.id()), quote(r.label()), r.minX(), r.minY(), r.maxX(), r.maxY());
    }

    private static String quote(String value) {
        // Only hardcoded names from Room and Clearance enter the export.
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("<", "\\u003c") + "\"";
    }

    private PreviewData() {}
}
