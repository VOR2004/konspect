package ru.itis.job.port;

import java.io.IOException;

import ru.itis.job.exception.JobFailure;

@FunctionalInterface
/** Сокращает расшифровку или объединяет частичные конспекты на языке лекции. */
public interface SummaryGenerator {
    String generate(String text, boolean merge) throws IOException, JobFailure;
}
