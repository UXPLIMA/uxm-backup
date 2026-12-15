package com.uxplima.backup.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

public final class Excludes {

    private final List<Pattern> patterns;
    private final List<String> written;

    private Excludes(List<Pattern> patterns, List<String> written) {
        this.patterns = List.copyOf(patterns);
        this.written = List.copyOf(written);
    }

    public static Excludes of(List<String> globs) {
        Objects.requireNonNull(globs, "globs");
        List<Pattern> compiled = new ArrayList<>();
        List<String> kept = new ArrayList<>();
        for (String glob : globs) {
            if (glob == null || glob.isBlank()) {
                continue;
            }
            String trimmed = glob.trim();
            compiled.add(Pattern.compile(regexOf(trimmed), Pattern.CASE_INSENSITIVE));
            kept.add(trimmed);
        }
        return new Excludes(compiled, kept);
    }

    public static Excludes none() {
        return new Excludes(List.of(), List.of());
    }

    public boolean excludes(String archivePath) {
        Objects.requireNonNull(archivePath, "archivePath");
        String path = archivePath.replace('\\', '/');
        for (Pattern pattern : patterns) {
            if (pattern.matcher(path).matches()) {
                return true;
            }
        }
        return false;
    }

    public List<String> globs() {
        return written;
    }

    public Excludes and(Excludes other) {
        Objects.requireNonNull(other, "other");
        List<String> both = new ArrayList<>(written);
        both.addAll(other.written);
        return of(both);
    }

    private static String regexOf(String glob) {
        StringBuilder out = new StringBuilder("\\A");
        String value = glob.replace('\\', '/').toLowerCase(Locale.ROOT);
        int index = 0;
        while (index < value.length()) {
            char current = value.charAt(index);
            if (value.startsWith("**/", index)) {
                out.append("(?:.*/)?");
                index += 3;
                continue;
            }
            if (current == '*') {
                boolean doubled = index + 1 < value.length() && value.charAt(index + 1) == '*';
                out.append(doubled ? ".*" : "[^/]*");
                index += doubled ? 2 : 1;
                continue;
            }
            if (current == '?') {
                out.append("[^/]");
                index++;
                continue;
            }
            out.append(Pattern.quote(String.valueOf(current)));
            index++;
        }
        if (!value.contains("*") && !value.contains("?")) {
            out.append("(/.*)?");
        }
        out.append("\\z");
        return out.toString();
    }
}
