package io.github.krushnatkhawale.blogify.gradle;

import groovy.json.JsonSlurper;
import org.gradle.api.GradleException;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

final class BlogSelection {

    private BlogSelection() {
    }

    static List<Entry> readEntries(File blogsJson) throws IOException {
        if (!blogsJson.isFile()) {
            return List.of();
        }

        Object parsed = new JsonSlurper().parse(blogsJson);
        if (!(parsed instanceof List<?> records)) {
            throw new GradleException("[Blogify] Expected a JSON array in " + blogsJson.getAbsolutePath());
        }

        List<Entry> entries = new ArrayList<>();
        for (Object record : records) {
            if (!(record instanceof Map<?, ?> entry)) {
                throw new GradleException("[Blogify] Expected blog entries in " + blogsJson.getAbsolutePath());
            }
            Object id = entry.get("id");
            Object title = entry.get("title");
            Object link = entry.get("link");
            if (!(title instanceof String titleValue) || !(link instanceof String linkValue)) {
                throw new GradleException("[Blogify] Blog entries must include string title and link fields in "
                        + blogsJson.getAbsolutePath());
            }
            entries.add(new Entry(id instanceof String idValue ? idValue : "", titleValue, linkValue));
        }
        return entries;
    }

    static String detectVersionedSubpath(File siteDir) throws IOException {
        Path root = siteDir.toPath().toAbsolutePath().normalize();
        for (Entry entry : readEntries(new File(siteDir, "blogs.json"))) {
            String publicPath = URI.create(entry.link()).getPath();
            if (publicPath == null || publicPath.isBlank() || publicPath.equals("/")) {
                continue;
            }

            String[] segments = publicPath.replaceAll("^/+|/+$", "").split("/");
            int end = segments.length;
            String lastSegment = segments[end - 1];
            if (lastSegment.equals(entry.id()) || lastSegment.equals(entry.id() + ".html")) {
                end--;
            }
            for (int start = 0; start < end; start++) {
                String candidatePath = String.join("/", java.util.Arrays.copyOfRange(segments, start, end));
                Path candidate = root.resolve(candidatePath).normalize();
                if (candidate.startsWith(root) && Files.isRegularFile(candidate.resolve("index.html"))) {
                    return candidatePath + "/";
                }
            }
        }
        return "";
    }

    static Entry select(List<Entry> entries, boolean interactive, InputStream input,
                        Consumer<String> output, String action) throws IOException {
        if (entries.isEmpty()) {
            return null;
        }
        if (!interactive || entries.size() == 1) {
            return entries.get(0);
        }

        int selectedIndex = readSelection(
                entries.stream().map(Entry::title).toList(),
                input,
                output,
                action);
        return entries.get(selectedIndex);
    }

    static int readSelection(List<String> titles, InputStream input,
                             Consumer<String> output, String action) throws IOException {
        output.accept("[Blogify] Select a blog to " + action + ":");
        for (int i = 0; i < titles.size(); i++) {
            output.accept("  " + (i + 1) + ". " + titles.get(i));
        }

        while (true) {
            output.accept("[Blogify] Enter a number [1]:");
            String selection = readConsoleLine(input);
            if (selection == null) {
                throw new GradleException("[Blogify] No selection received from the console.");
            }
            if (selection.isBlank()) {
                return 0;
            }
            try {
                int selectedIndex = Integer.parseInt(selection) - 1;
                if (selectedIndex >= 0 && selectedIndex < titles.size()) {
                    return selectedIndex;
                }
            } catch (NumberFormatException ignored) {
            }
            output.accept("[Blogify] Enter a number between 1 and " + titles.size() + ".");
        }
    }

    private static String readConsoleLine(InputStream input) throws IOException {
        StringBuilder line = new StringBuilder();
        int current;
        while ((current = input.read()) != -1) {
            if (current == '\n') {
                break;
            }
            if (current != '\r') {
                line.append((char) current);
            }
        }
        return current == -1 && line.isEmpty() ? null : line.toString().trim();
    }

    record Entry(String id, String title, String link) {
    }
}
