package ru.habr.hibernate.example;

import lombok.extern.slf4j.Slf4j;
import ru.habr.hibernate.example.app.HabrApplication;

@Slf4j
public class Main {

    public static void main(String[] args) {

        HabrApplication application = new HabrApplication();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Получен сигнал завершения приложения");
            application.stop();
        }));

        application.start();
    }
}
