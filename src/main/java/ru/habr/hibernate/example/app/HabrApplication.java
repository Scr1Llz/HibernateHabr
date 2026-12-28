package ru.habr.hibernate.example.app;

import lombok.extern.slf4j.Slf4j;
import org.h2.tools.Server;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.parser.HabrParser;
import ru.habr.hibernate.example.repository.AuthorRepository;
import ru.habr.hibernate.example.repository.CategoryRepository;
import ru.habr.hibernate.example.repository.PublicationRepository;
import ru.habr.hibernate.example.scheduler.HabrScheduler;
import ru.habr.hibernate.example.service.HabrSyncService;

import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
public class HabrApplication {

    private final HabrParser habrParser;
    private final long intervalSeconds;

    private SessionFactory sessionFactory;
    private Server webServer;
    private HabrScheduler scheduler;

    public HabrApplication(HabrParser habrParser, long intervalSeconds) {
        if (habrParser == null) {
            throw new IllegalArgumentException("Парсер не может быть null");
        }

        if (intervalSeconds <= 0) {
            throw new IllegalArgumentException("Интервал должен быть больше нуля");
        }

        this.habrParser = habrParser;
        this.intervalSeconds = intervalSeconds;
    }

    public void start() {
        try {
            startH2Console();

            sessionFactory = new Configuration()
                    .configure()
                    .buildSessionFactory();

            AuthorRepository authorRepository =
                    new AuthorRepository(sessionFactory);

            CategoryRepository categoryRepository =
                    new CategoryRepository(sessionFactory);

            PublicationRepository publicationRepository =
                    new PublicationRepository(sessionFactory);

            PublicationMapper publicationMapper =
                    new PublicationMapper();

            HabrSyncService syncService = new HabrSyncService(
                    sessionFactory,
                    authorRepository,
                    categoryRepository,
                    publicationRepository,
                    publicationMapper
            );

            log.info("Источник данных: {}",
                    habrParser.getClass().getSimpleName());

            Runnable syncTask = () -> {
                List<ParsedPublicationDto> parsedArticles =
                        habrParser.parseArticles();

                if (parsedArticles != null && !parsedArticles.isEmpty()) {
                    syncService.saveOrUpdateArticles(parsedArticles);

                    log.info(
                            "Синхронизировано статей: {}",
                            parsedArticles.size()
                    );
                } else {
                    log.info("Новых данных не получено.");
                }
            };

            scheduler = new HabrScheduler(
                    syncTask,
                    intervalSeconds,
                    TimeUnit.SECONDS
            );

            scheduler.start();

        } catch (Exception e) {
            log.error("Ошибка при запуске приложения", e);
            stop();
            throw new IllegalStateException(
                    "Не удалось запустить приложение", e
            );
        }
    }

    private void startH2Console() throws SQLException {
        webServer = Server.createWebServer(
                "-web",
                "-webPort",
                "8082"
        ).start();

        log.info("H2 консоль доступна по адресу: {}", webServer.getURL());
    }

    public void stop() {
        log.info("Остановка приложения, закрытие соединений...");

        if (scheduler != null) {
            scheduler.stop();
            scheduler = null;
        }

        if (sessionFactory != null && !sessionFactory.isClosed()) {
            sessionFactory.close();
            sessionFactory = null;
        }

        if (webServer != null) {
            webServer.stop();
            webServer = null;
        }

        log.info("Ресурсы успешно освобождены.");
    }
}
