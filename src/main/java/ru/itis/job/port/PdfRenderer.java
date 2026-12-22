package ru.itis.job.port;

import java.io.IOException;

@FunctionalInterface
/** Формирует PDF с названием лекции и текстом конспекта. */
public interface PdfRenderer {
    byte[] render(String title, String summary) throws IOException;
}
