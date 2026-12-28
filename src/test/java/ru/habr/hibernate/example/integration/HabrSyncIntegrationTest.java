package ru.habr.hibernate.example.integration;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Publication;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.repository.AuthorRepository;
import ru.habr.hibernate.example.repository.CategoryRepository;
import ru.habr.hibernate.example.repository.PublicationRepository;
import ru.habr.hibernate.example.service.HabrSyncService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HabrSyncIntegrationTest {

    private SessionFactory sessionFactory;
    private HabrSyncService syncService;

    @BeforeEach
    void setUp() {
        sessionFactory = new Configuration()
                .configure("hibernate.cfg.xml")
                .buildSessionFactory();

        syncService = new HabrSyncService(
                sessionFactory,
                new AuthorRepository(sessionFactory),
                new CategoryRepository(sessionFactory),
                new PublicationRepository(sessionFactory),
                new PublicationMapper()
        );
    }

    @AfterEach
    void tearDown() {
        if (sessionFactory != null && !sessionFactory.isClosed()) {
            sessionFactory.close();
        }
    }

    @Test
    void shouldSavePublicationsWithoutDuplicatingAuthorsAndCategories() {
        ParsedPublicationDto first = createDto(
                "Первая статья",
                "https://habr.com/articles/100001/",
                1000,
                new BigDecimal("4.50")
        );

        ParsedPublicationDto second = createDto(
                "Вторая статья",
                "https://habr.com/articles/100002/",
                2000,
                new BigDecimal("4.50")
        );

        syncService.saveOrUpdateArticles(List.of(first, second));

        assertEquals(2, count("SELECT COUNT(p) FROM Publication p"));
        assertEquals(1, count("SELECT COUNT(a) FROM Author a"));
        assertEquals(1, count("SELECT COUNT(c) FROM Category c"));
        assertEquals(2, count("SELECT COUNT(i) FROM Info i"));
        assertEquals(2, count("SELECT COUNT(p) FROM Publication p JOIN p.categories c"));
    }

    @Test
    void shouldUpdatePublicationOnRepeatedSynchronization() {
        ParsedPublicationDto first = createDto(
                "Старая статья",
                "https://habr.com/articles/200001/",
                1000,
                new BigDecimal("3.50")
        );

        ParsedPublicationDto updated = createDto(
                "Обновлённая статья",
                "https://habr.com/articles/200001/",
                5000,
                new BigDecimal("4.95")
        );

        syncService.saveOrUpdateArticles(List.of(first));
        syncService.saveOrUpdateArticles(List.of(updated));

        assertEquals(1, count("SELECT COUNT(p) FROM Publication p"));
        assertEquals(1, count("SELECT COUNT(a) FROM Author a"));
        assertEquals(1, count("SELECT COUNT(c) FROM Category c"));

        try (Session session = sessionFactory.openSession()) {
            Publication publication = session.createQuery(
                            "SELECT p FROM Publication p " +
                                    "JOIN FETCH p.author " +
                                    "JOIN FETCH p.info " +
                                    "WHERE p.info.fullTextUrl = :url",
                            Publication.class)
                    .setParameter("url", updated.fullTextUrl())
                    .getSingleResult();

            assertEquals("Обновлённая статья", publication.getTitle());
            assertEquals(5000, publication.getViewsCount());
            assertEquals(
                    new BigDecimal("4.95"),
                    publication.getAuthor().getRating()
            );
        }
    }

    @Test
    void shouldRollbackAllChangesWhenPublicationIsInvalid() {
        ParsedPublicationDto invalid = new ParsedPublicationDto(
                null,
                LocalDateTime.now(),
                5,
                1000,
                "Тестовый текст",
                "https://example.com/image.jpg",
                "https://habr.com/articles/300001/",
                new ParsedPublicationDto.ParsedAuthorDto(
                        "rollback-author",
                        "Автор для отката",
                        new BigDecimal("4.50"),
                        100
                ),
                List.of(
                        new ParsedPublicationDto.ParsedCategoryDto(
                                "rollback-category",
                                "Категория для отката"
                        )
                )
        );

        syncService.saveOrUpdateArticles(List.of(invalid));

        assertEquals(0, count("SELECT COUNT(a) FROM Author a"));
        assertEquals(0, count("SELECT COUNT(c) FROM Category c"));
        assertEquals(0, count("SELECT COUNT(p) FROM Publication p"));
        assertEquals(0, count("SELECT COUNT(i) FROM Info i"));
    }

    @Test
    void shouldKeepPublicationInHashSetAfterSaving() {
        Author author = new Author();
        author.setNickname("hash-author");
        author.setName("Автор проверки");
        author.setRating(new BigDecimal("4.50"));
        author.setFollowersCount(100);

        Publication publication = new Publication();
        publication.setTitle("Проверка hashCode");
        publication.setAuthor(author);

        author.addPublication(publication);

        Set<Publication> publications = new HashSet<>();
        publications.add(publication);

        assertTrue(publications.contains(publication));
        assertNull(publication.getId());

        try (Session session = sessionFactory.openSession()) {
            Transaction transaction = session.beginTransaction();

            try {
                session.persist(author);
                transaction.commit();
            } catch (Exception e) {
                if (transaction.isActive()) {
                    transaction.rollback();
                }
                throw e;
            }
        }

        assertNotNull(publication.getId());
        assertTrue(publications.contains(publication));

        Publication samePublication = new Publication();
        samePublication.setId(publication.getId());

        assertEquals(publication, samePublication);
        assertEquals(publication.hashCode(), samePublication.hashCode());
    }

    private long count(String hql) {
        try (Session session = sessionFactory.openSession()) {
            return session.createQuery(hql, Long.class).getSingleResult();
        }
    }

    private ParsedPublicationDto createDto(
            String title,
            String url,
            Integer views,
            BigDecimal rating
    ) {
        return new ParsedPublicationDto(
                title,
                LocalDateTime.of(2026, 12, 28, 12, 0),
                5,
                views,
                "Текст предварительного просмотра",
                "https://example.com/image.jpg",
                url,
                new ParsedPublicationDto.ParsedAuthorDto(
                        "shared-author",
                        "Общий автор",
                        rating,
                        1200
                ),
                List.of(
                        new ParsedPublicationDto.ParsedCategoryDto(
                                "java",
                                "Java"
                        )
                )
        );
    }
}
