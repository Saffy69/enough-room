package org.enoughroom.core;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import org.enoughroom.core.Clearance.*;

/** All legal sideboard translations for one chair. No monotonicity assumption. */
public final class RailStudy {
    public record Plan(int slideCm, boolean meetsMargin, int verifiedCm, String obstacle) {}

    private final Report[] reports = new Report[Room.MAX_SLIDE_CM + 1];

    private RailStudy() {}

    public static RailStudy compute(Room.Chair chair) {
        RailStudy study = new RailStudy();
        for (int i = 0; i < study.reports.length; i++) study.reports[i] = Clearance.along(chair, i);
        return study;
    }

    public Report at(int slideCm) { return reports[slideCm]; }

    /** Prefer the first verified move. If none fits, show the first position
     * with the highest lower bound, explicitly marked infeasible. */
    public Plan plan(int marginCm) {
        int best = -1;
        for (int i = 0; i < reports.length; i++) {
            Report r = reports[i];
            if (r.atMargin(marginCm) == Verdict.CLEAR) return planAt(i, true);
            if (r.atMargin(0) == Verdict.CLEAR &&
                    (best < 0 || r.lowerBound() > reports[best].lowerBound())) best = i;
        }
        return best < 0 ? new Plan(-1, false, 0, "") : planAt(best, false);
    }

    private Plan planAt(int i, boolean fits) {
        Report r = at(i);
        return new Plan(i, fits, r.guaranteedCm(), r.closest().obstacle());
    }

    // Generated from this same source during the APK build. Keep the complete
    // double-precision reports so that a spatial drag never runs geometry on a frame.
    public void write(DataOutput out) throws IOException {
        out.writeInt(reports.length);
        for (Report r : reports) {
            out.writeDouble(r.sampledMinimum());
            out.writeDouble(r.lowerBound());
            out.writeDouble(r.closestAt());
            Reading c = r.closest();
            writePair(out, c.partId(), c.part(), c.obstacleId(), c.obstacle(), c.onObstacle());
            Event e = r.firstContact();
            out.writeBoolean(e != null);
            if (e != null) {
                out.writeDouble(e.progress());
                writePair(out, e.partId(), e.part(), e.obstacleId(), e.obstacle(), e.point());
            }
        }
    }

    private static void writePair(DataOutput out, String partId, String part, String id,
                                  String name, Point point) throws IOException {
        out.writeUTF(partId);
        out.writeUTF(part);
        out.writeUTF(id);
        out.writeUTF(name);
        out.writeDouble(point.x());
        out.writeDouble(point.y());
    }

    public static RailStudy read(DataInput in) throws IOException {
        RailStudy study = new RailStudy();
        if (in.readInt() != study.reports.length) throw new IOException("Wrong rail length");
        for (int i = 0; i < study.reports.length; i++) {
            double minimum = in.readDouble(), lower = in.readDouble(), closest = in.readDouble();
            Reading reading = new Reading(minimum, in.readUTF(), in.readUTF(), in.readUTF(), in.readUTF(),
                    new Point(in.readDouble(), in.readDouble()));
            Event hit = in.readBoolean() ? new Event(in.readDouble(), in.readUTF(), in.readUTF(),
                    in.readUTF(), in.readUTF(), new Point(in.readDouble(), in.readDouble())) : null;
            study.reports[i] = new Report(minimum, lower, closest, reading, hit);
        }
        return study;
    }
}
