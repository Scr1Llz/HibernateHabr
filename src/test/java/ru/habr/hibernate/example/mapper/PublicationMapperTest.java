package ru.habr.hibernate.example.mapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.entity.Info;
import ru.habr.hibernate.example.entity.Publication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PublicationMapperTest {

    private PublicationMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new PublicationMapper();
    }

    @Test
    void shouldCreatePublicationWithCorrectRelationships() {
        ParsedPublicationDto dto = createDto();

        Author author = mapper.toAuthorEntity(dto.author());
        Category category = mapper.toCategoryEntity(dto.categories().get(0));

        Publication publication = mapper.toPublicationEntity(
                dto,
                author,
                Set.of(category)
        );

        assertEquals(dto.title(), publication.getTitle());
        assertEquals(dto.publishedAt(), publication.getPublishedAt());
        assertEquals(dto.readingTime(), publication.getReadingTime());
        assertEquals(dto.viewsCount(), publication.getViewsCount());
        assertEquals(dto.previewText(), publication.getPreviewText());

        assertNotNull(publication.getInfo());
        assertEquals(dto.imageUrl(), publication.getInfo().getImageUrl());
        assertEquals(dto.fullTextUrl(), publication.getInfo().getFullTextUrl());

        assertSame(publication, publication.getInfo().getPublication());

        assertSame(author, publication.getAuthor());
        assertTrue(author.getPublications().contains(publication));

        assertTrue(publication.getCategories().contains(category));
        assertTrue(category.getPublications().contains(publication));
    }

    @Test
    void shouldUpdatePublicationWithoutLosingId() {
        Author oldAuthor = new Author();
        oldAuthor.setNickname("old-author");
        oldAuthor.setName("Старый автор");

        Author newAuthor = mapper.toAuthorEntity(createDto().author());

        Category oldCategory = new Category();
        oldCategory.setSlug("old-category");
        oldCategory.setTitle("Старая категория");

        Category newCategory = mapper.toCategoryEntity(
                createDto().categories().get(0)
        );

        Publication publication = new Publication();
        publication.setId(42L);
        publication.setTitle("Старая публикация");

        oldAuthor.addPublication(publication);
        publication.addCategory(oldCategory);

        Info info = new Info();
        info.setImageUrl("https://example.com/old.jpg");
        info.setFullTextUrl("https://habr.com/old");
        publication.setInfo(info);

        ParsedPublicationDto dto = createDto();

        mapper.updatePublicationEntity(
                publication,
                dto,
                newAuthor,
                Set.of(newCategory)
        );

        assertEquals(42L, publication.getId());
        assertEquals(dto.title(), publication.getTitle());
        assertEquals(dto.viewsCount(), publication.getViewsCount());

        assertSame(newAuthor, publication.getAuthor());
        assertFalse(oldAuthor.getPublications().contains(publication));
        assertTrue(newAuthor.getPublications().contains(publication));

        assertFalse(publication.getCategories().contains(oldCategory));
        assertTrue(publication.getCategories().contains(newCategory));
        assertFalse(oldCategory.getPublications().contains(publication));
        assertTrue(newCategory.getPublications().contains(publication));

        assertEquals(dto.imageUrl(), publication.getInfo().getImageUrl());
        assertEquals(dto.fullTextUrl(), publication.getInfo().getFullTextUrl());
        assertSame(publication, publication.getInfo().getPublication());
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
                java.util.List.of(
                        new ParsedPublicationDto.ParsedCategoryDto(
                                "java",
                                "Java"
                        )
                )
        );
    }
}
