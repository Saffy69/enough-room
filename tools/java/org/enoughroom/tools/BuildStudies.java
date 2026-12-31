package org.enoughroom.tools;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.enoughroom.core.RailStudy;
import org.enoughroom.core.Room;

public final class BuildStudies {
    public static void main(String[] args) throws IOException {
        Path directory = Files.createDirectories(Path.of(args[0]));
        for (var chair : Room.Chair.values()) {
            try (var out = new DataOutputStream(Files.newOutputStream(directory.resolve(chair.name() + ".bin")))) {
                RailStudy.compute(chair).write(out);
            }
        }
    }
}
