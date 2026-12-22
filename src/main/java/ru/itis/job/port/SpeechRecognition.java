package ru.itis.job.port;

import java.io.IOException;
import java.net.URI;
import java.util.Optional;

import ru.itis.job.exception.JobFailure;

/** Запускает асинхронное распознавание, получает текст и удаляет результат. */
public interface SpeechRecognition {
    String start(URI audio) throws IOException, JobFailure;
    Optional<String> result(String operation) throws IOException, JobFailure;
    void delete(String operation) throws IOException;
}
