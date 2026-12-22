package ru.itis.job.port;

import java.io.IOException;
import java.io.InputStream;

@FunctionalInterface
/** Принимает поток исходного видео с известным размером и сроком загрузки. */
public interface VideoStorage {
    void upload(String key, InputStream source, long size, long deadlineNanos) throws IOException;
}
