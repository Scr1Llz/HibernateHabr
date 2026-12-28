package ru.habr.hibernate.example.app;

import lombok.extern.slf4j.Slf4j;
import org.h2.tools.Server;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.parser.HabrParser;
import ru.habr.hibernate.example.parser.MockHabrParser;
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

    private SessionFactory sessionFactory;
    private Server webServer;
    private HabrScheduler scheduler;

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

            HabrParser habrParser = new MockHabrParser();

            log.info("Источник данных: MockHabrParser");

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
                    10,
                    TimeUnit.SECONDS
            );

            scheduler.start();

        } catch (Exception e) {
            log.error("Ошибка при запуске приложения", e);
            stop();
            throw new IllegalStateException("Не удалось запустить приложение", e);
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
