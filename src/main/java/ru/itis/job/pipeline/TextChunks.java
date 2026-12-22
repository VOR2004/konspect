package ru.itis.job.pipeline;

import java.util.ArrayList;
import java.util.List;

/** Делит расшифровку на части ограниченного размера с учётом границ текста. */
public final class TextChunks {
    private TextChunks() { }
    public static List<String> split(String text, int limit) {
        List<String> result = new ArrayList<>();
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(start + limit, text.length());
            if (end < text.length()) {
                int boundary = text.lastIndexOf(' ', end);
                if (boundary > start + limit / 2) { end = boundary; }
                if (end > start && Character.isHighSurrogate(text.charAt(end - 1))) { end--; }
            }
            String part = text.substring(start, end).strip();
            if (!part.isEmpty()) { result.add(part); }
            start = end;
        }
        return List.copyOf(result);
    }
}
