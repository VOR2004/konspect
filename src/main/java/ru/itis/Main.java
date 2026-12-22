package ru.itis;

import java.io.IOException;

import ru.itis.application.ApplicationBootstrap;
import ru.itis.config.AppConfig;

/** Точка входа: читает конфигурацию и запускает web либо worker. */
public final class Main {
    private Main() { }

    public static void main(String[] args) throws IOException {
        new ApplicationBootstrap(new AppConfig()).start();
    }
}
