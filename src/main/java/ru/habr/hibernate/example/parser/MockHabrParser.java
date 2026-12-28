package ru.habr.hibernate.example.parser;

import lombok.extern.slf4j.Slf4j;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
public class MockHabrParser implements HabrParser {

    @Override
    public List<ParsedPublicationDto> parseArticles() {

        log.info("Используется MockHabrParser");

        ParsedPublicationDto.ParsedAuthorDto javaAuthor =
                new ParsedPublicationDto.ParsedAuthorDto(
                        "java_developer",
                        "Java Developer",
                        new BigDecimal("4.85"),
                        2500
                );

        ParsedPublicationDto.ParsedAuthorDto backendAuthor =
                new ParsedPublicationDto.ParsedAuthorDto(
                        "backend_master",
                        "Backend Master",
                        new BigDecimal("4.70"),
                        1800
                );

        ParsedPublicationDto.ParsedCategoryDto javaCategory =
                new ParsedPublicationDto.ParsedCategoryDto(
                        "java",
                        "Разработка на Java"
                );

        ParsedPublicationDto.ParsedCategoryDto databaseCategory =
                new ParsedPublicationDto.ParsedCategoryDto(
                        "databases",
                        "Базы данных"
                );

        ParsedPublicationDto.ParsedCategoryDto testingCategory =
                new ParsedPublicationDto.ParsedCategoryDto(
                        "testing",
                        "Тестирование"
                );

        LocalDateTime publishedAt =
                LocalDateTime.of(2026, 12, 29, 10, 0);

        List<ParsedPublicationDto> articles = List.of(

                new ParsedPublicationDto(
                        "Работа с Hibernate и H2 в Java",
                        publishedAt,
                        7,
                        1250,
                        "Рассматриваем работу Hibernate ORM и базы данных H2.",
                        "https://example.com/hibernate.jpg",
                        "https://habr.com/ru/articles/900001/",
                        javaAuthor,
                        List.of(javaCategory, databaseCategory)
                ),

                new ParsedPublicationDto(
                        "Тестирование Java-приложений с JUnit 5",
                        publishedAt,
                        6,
                        980,
                        "Разбираем модульное и интеграционное тестирование.",
                        "https://example.com/testing.jpg",
                        "https://habr.com/ru/articles/900002/",
                        javaAuthor,
                        List.of(javaCategory, testingCategory)
                ),

                new ParsedPublicationDto(
                        "Основы многослойной архитектуры",
                        publishedAt,
                        9,
                        2100,
                        "Знакомимся с разделением приложения на слои.",
                        "https://example.com/backend.jpg",
                        "https://habr.com/ru/articles/900003/",
                        backendAuthor,
                        List.of(javaCategory, databaseCategory)
                )
        );

        log.info("MockHabrParser подготовил {} статей", articles.size());

        return articles;
    }
}
