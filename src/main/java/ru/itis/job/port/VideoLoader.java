package ru.itis.job.port;

import java.io.IOException;

import ru.itis.job.exception.InvalidVideoException;

@FunctionalInterface
/** Проверяет публичное видео и потоково сохраняет его по заданному ключу. */
public interface VideoLoader {
    void load(String publicUrl, String objectKey) throws IOException, InvalidVideoException;
}
