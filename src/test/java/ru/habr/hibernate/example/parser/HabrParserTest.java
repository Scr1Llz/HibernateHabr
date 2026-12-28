package ru.habr.hibernate.example.parser;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HabrParserTest {

    private RealHabrParser parser;

    @BeforeEach
    void setUp() {
        parser = new RealHabrParser();
    }

    @Test
    void shouldParseArticlesFromFirstPage() throws IOException {
        String html = readHtml("articles-page1.html");

        List<ParsedPublicationDto> articles = parser.parseHtml(html);

        assertFalse(articles.isEmpty(), "Первая страница должна содержать статьи");
        assertTrue(articles.size() <= 10);

        for (ParsedPublicationDto article : articles) {
            assertNotNull(article.title());
            assertFalse(article.title().isBlank());

            assertNotNull(article.fullTextUrl());
            assertTrue(article.fullTextUrl().startsWith("https://habr.com/"));

            assertNotNull(article.author());
            assertNotNull(article.author().nickname());
            assertFalse(article.author().nickname().isBlank());
        }

        Set<String> urls = new HashSet<>();

        for (ParsedPublicationDto article : articles) {
            urls.add(article.fullTextUrl());
        }

        assertEquals(articles.size(), urls.size(),
                "В списке не должно быть дублирующихся публикаций");
    }

    @Test
    void shouldParseArticlesFromSecondPage() throws IOException {
        String html = readHtml("articles-page2.html");

        List<ParsedPublicationDto> articles = parser.parseHtml(html);

        assertFalse(articles.isEmpty(), "Вторая страница должна содержать статьи");
        assertTrue(articles.size() <= 10);

        for (ParsedPublicationDto article : articles) {
            assertNotNull(article.title());
            assertNotNull(article.fullTextUrl());
            assertNotNull(article.author());
        }
    }

    private String readHtml(String fileName) throws IOException {
        String resourcePath = "/parser/" + fileName;

        try (InputStream input =
                     getClass().getResourceAsStream(resourcePath)) {

            assertNotNull(input, "Не найден HTML-файл: " + resourcePath);

            return new String(
                    input.readAllBytes(),
                    StandardCharsets.UTF_8
            );
        }
    }
}
