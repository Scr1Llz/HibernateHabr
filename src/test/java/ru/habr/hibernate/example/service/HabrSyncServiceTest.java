package ru.habr.hibernate.example.service;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.entity.Info;
import ru.habr.hibernate.example.entity.Publication;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.repository.AuthorRepository;
import ru.habr.hibernate.example.repository.CategoryRepository;
import ru.habr.hibernate.example.repository.PublicationRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HabrSyncServiceTest {

    @Mock
    private SessionFactory sessionFactory;

    @Mock
    private Session session;

    @Mock
    private Transaction transaction;

    @Mock
    private AuthorRepository authorRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private PublicationRepository publicationRepository;

    @Spy
    private PublicationMapper publicationMapper = new PublicationMapper();

    private HabrSyncService syncService;
    private ParsedPublicationDto dto;

    @BeforeEach
    void setUp() {
        when(sessionFactory.getCurrentSession()).thenReturn(session);
        when(session.beginTransaction()).thenReturn(transaction);

        syncService = new HabrSyncService(
                sessionFactory,
                authorRepository,
                categoryRepository,
                publicationRepository,
                publicationMapper
        );

        dto = createDto();
    }

    @Test
    void shouldSaveNewEntitiesAndCommitTransaction() {
        when(authorRepository.findByNickname("test-author"))
                .thenReturn(Optional.empty());

        when(authorRepository.save(any(Author.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(categoryRepository.findBySlug("java"))
                .thenReturn(Optional.empty());

        when(categoryRepository.save(any(Category.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(publicationRepository.findByFullTextUrl(dto.fullTextUrl()))
                .thenReturn(Optional.empty());

        syncService.saveOrUpdateArticles(List.of(dto));

        verify(authorRepository).save(any(Author.class));
        verify(categoryRepository).save(any(Category.class));

        ArgumentCaptor<Publication> captor =
                ArgumentCaptor.forClass(Publication.class);

        verify(publicationRepository).save(captor.capture());

        Publication savedPublication = captor.getValue();

        assertEquals(dto.title(), savedPublication.getTitle());
        assertNotNull(savedPublication.getAuthor());
        assertNotNull(savedPublication.getInfo());
        assertEquals(dto.fullTextUrl(),
                savedPublication.getInfo().getFullTextUrl());
        assertEquals(1, savedPublication.getCategories().size());

        verify(transaction).commit();
        verify(transaction, never()).rollback();
    }

    @Test
    void shouldUpdateExistingPublicationWithoutDuplicates() {
        Author existingAuthor = new Author();
        existingAuthor.setNickname("test-author");
        existingAuthor.setName("Старое имя");
        existingAuthor.setRating(new BigDecimal("3.50"));

        Category existingCategory = new Category();
        existingCategory.setSlug("java");
        existingCategory.setTitle("Старая категория");

        Publication existingPublication = new Publication();
        existingPublication.setId(42L);
        existingPublication.setTitle("Старая статья");

        existingAuthor.addPublication(existingPublication);
        existingPublication.addCategory(existingCategory);

        Info info = new Info();
        info.setFullTextUrl(dto.fullTextUrl());
        existingPublication.setInfo(info);

        when(authorRepository.findByNickname("test-author"))
                .thenReturn(Optional.of(existingAuthor));

        when(categoryRepository.findBySlug("java"))
                .thenReturn(Optional.of(existingCategory));

        when(publicationRepository.findByFullTextUrl(dto.fullTextUrl()))
                .thenReturn(Optional.of(existingPublication));

        syncService.saveOrUpdateArticles(List.of(dto));

        assertEquals(42L, existingPublication.getId());
        assertEquals(dto.title(), existingPublication.getTitle());
        assertEquals(dto.viewsCount(), existingPublication.getViewsCount());
        assertEquals(dto.author().rating(), existingAuthor.getRating());

        verify(authorRepository, never()).save(any(Author.class));
        verify(categoryRepository, never()).save(any(Category.class));
        verify(publicationRepository, never()).save(any(Publication.class));

        verify(transaction).commit();
        verify(transaction, never()).rollback();
    }

    @Test
    void shouldRollbackTransactionWhenErrorOccurs() {
        when(authorRepository.findByNickname("test-author"))
                .thenReturn(Optional.empty());

        when(authorRepository.save(any(Author.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(categoryRepository.findBySlug("java"))
                .thenThrow(new RuntimeException("Тестовая ошибка"));

        when(transaction.isActive()).thenReturn(true);

        syncService.saveOrUpdateArticles(List.of(dto));

        verify(transaction).rollback();
        verify(transaction, never()).commit();

        verify(publicationRepository, never())
                .save(any(Publication.class));
    }

    private ParsedPublicationDto createDto() {
        return new ParsedPublicationDto(
                "Тестовая статья",
                LocalDateTime.of(2026, 12, 28, 12, 0),
                5,
                1500,
                "Текст предварительного просмотра",
                "https://example.com/image.jpg",
                "https://habr.com/ru/articles/123456/",
                new ParsedPublicationDto.ParsedAuthorDto(
                        "test-author",
                        "Тестовый автор",
                        new BigDecimal("4.85"),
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
