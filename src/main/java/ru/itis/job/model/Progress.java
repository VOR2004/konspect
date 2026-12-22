package ru.itis.job.model;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;

/** Ключи промежуточных файлов и курсоры этапов; содержимое файлов хранится в Object Storage. */
public final class Progress {
    private static final Gson JSON = new Gson();
    public String videoKey = "";
    public double duration;
    public List<AudioPart> parts = new ArrayList<>();
    public int textPart;
    public int textChunk;
    public List<String> summaries = new ArrayList<>();
    public List<String> merged = new ArrayList<>();
    public int mergeCursor;

    /** Файлы и операция распознавания одной части аудио. */
    public record AudioPart(String key, String operation, String transcript) { }
    public String toJson() { return JSON.toJson(this); }
    public static Progress fromJson(String value) {
        return JSON.fromJson(value, Progress.class);
    }
    public Progress copy() { return fromJson(toJson()); }
}
