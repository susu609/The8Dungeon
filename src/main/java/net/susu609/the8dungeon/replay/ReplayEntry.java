package net.susu609.the8dungeon.replay;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * One recording in the list. A .mcpr file is
 * a zip with its facts in metaData.json.
 */
record ReplayEntry(Path file, String name,
                   long date, int duration) {
    private static final String EXTENSION =
            ".mcpr";

    /**
     * Newest first. A file that cannot be
     * read is left out.
     */
    static List<ReplayEntry> readAll(
            Path folder) throws IOException {
        List<ReplayEntry> entries =
                new ArrayList<>();
        try (Stream<Path> files = Files.list(
                folder)) {
            for (Path file : files.filter(
                            ReplayEntry::isRecording)
                    .toList()) {
                try {
                    entries.add(read(file));
                } catch (IOException |
                         RuntimeException e) {
                    ReplayView.LOGGER.warn(
                            "Could not read " +
                                    "the " +
                                    "replay {}",
                            file, e);
                }
            }
        }
        entries.sort(Comparator.comparingLong(
                ReplayEntry::date).reversed());
        return entries;
    }

    private static boolean isRecording(
            Path file) {
        return Files.isRegularFile(file) &&
                file.getFileName().toString()
                        .endsWith(EXTENSION);
    }

    private static ReplayEntry read(Path file)
            throws IOException {
        try (ZipFile zip = new ZipFile(
                file.toFile())) {
            ZipEntry meta = zip.getEntry(
                    "metaData.json");
            if (meta == null)
                throw new IOException(
                        "No metaData.json");
            try (Reader reader =
                         new InputStreamReader(
                    zip.getInputStream(meta),
                    StandardCharsets.UTF_8)) {
                JsonObject json =
                        JsonParser.parseReader(
                                        reader)
                                .getAsJsonObject();
                return new ReplayEntry(file,
                        ReplayModBridge.nameOf(
                                file),
                        json.get("date")
                                .getAsLong(),
                        json.get("duration")
                                .getAsInt());
            }
        }
    }

    /**
     * 83000 becomes 1:23.
     */
    static String clock(int millis) {
        int seconds = millis / 1000;
        return seconds / 60 + ":" +
                (seconds % 60 < 10 ? "0" : "") +
                seconds % 60;
    }
}
