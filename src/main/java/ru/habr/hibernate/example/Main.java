package ru.habr.hibernate.example;

import lombok.extern.slf4j.Slf4j;
import ru.habr.hibernate.example.app.HabrApplication;
import ru.habr.hibernate.example.parser.HabrParser;
import ru.habr.hibernate.example.parser.MockHabrParser;
import ru.habr.hibernate.example.parser.RealHabrParser;

import java.util.Arrays;

@Slf4j
public class Main {

    public static void main(String[] args) {

        boolean mockMode = Arrays.asList(args).contains("--mock");

        HabrParser parser;
        long intervalSeconds;

        if (mockMode) {
            parser = new MockHabrParser();
            intervalSeconds = 10;
        } else {
            parser = new RealHabrParser();
            intervalSeconds = 300;
        }

        HabrApplication application = new HabrApplication(
                parser,
                intervalSeconds
        );

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Получен сигнал завершения приложения");
            application.stop();
        }));

        application.start();
    }
}
