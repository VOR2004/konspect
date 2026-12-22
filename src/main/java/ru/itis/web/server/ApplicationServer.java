package ru.itis.web.server;

/** Жизненный цикл запущенного HTTP-сервера web либо worker. */
public interface ApplicationServer extends AutoCloseable {
    int port();

    @Override
    void close();
}
