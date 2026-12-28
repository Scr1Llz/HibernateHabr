package ru.habr.hibernate.example.service;

import lombok.extern.slf4j.Slf4j;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.entity.Publication;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.repository.AuthorRepository;
import ru.habr.hibernate.example.repository.CategoryRepository;
import ru.habr.hibernate.example.repository.PublicationRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
public class HabrSyncService {

    private final SessionFactory sessionFactory;
    private final AuthorRepository authorRepository;
    private final CategoryRepository categoryRepository;
    private final PublicationRepository publicationRepository;
    private final PublicationMapper publicationMapper;

    public HabrSyncService(
            SessionFactory sessionFactory,
            AuthorRepository authorRepository,
            CategoryRepository categoryRepository,
            PublicationRepository publicationRepository,
            PublicationMapper publicationMapper
    ) {
        this.sessionFactory = sessionFactory;
        this.authorRepository = authorRepository;
        this.categoryRepository = categoryRepository;
        this.publicationRepository = publicationRepository;
        this.publicationMapper = publicationMapper;
    }

    public void saveOrUpdateArticles(List<ParsedPublicationDto> articles) {
        if (articles == null || articles.isEmpty()) {
            log.info("Список статей пуст. Синхронизация не требуется.");
            return;
        }

        log.info("Начало синхронизации. Количество статей: {}", articles.size());

        for (ParsedPublicationDto dto : articles) {
            if (dto == null) {
                log.error("Получена пустая публикация. Пропускаем запись.");
                continue;
            }

            saveOrUpdateSingleArticle(dto);
        }

        log.info("Синхронизация завершена.");
    }

    private void saveOrUpdateSingleArticle(ParsedPublicationDto dto) {
        Transaction transaction = null;

        try {
            Session session = sessionFactory.getCurrentSession();
            transaction = session.beginTransaction();

            Author author = authorRepository.findByNickname(dto.author().nickname())
                    .map(existingAuthor -> {
                        publicationMapper.updateAuthorEntity(
                                existingAuthor,
                                dto.author()
                        );
                        return existingAuthor;
                    })
                    .orElseGet(() -> {
                        Author newAuthor = publicationMapper.toAuthorEntity(
                                dto.author()
                        );
                        return authorRepository.save(newAuthor);
                    });

            Set<Category> categories = new HashSet<>();

            List<ParsedPublicationDto.ParsedCategoryDto> parsedCategories =
                    dto.categories() == null ? List.of() : dto.categories();

            for (ParsedPublicationDto.ParsedCategoryDto catDto : parsedCategories) {
                Category category = categoryRepository.findBySlug(catDto.slug())
                        .map(existingCategory -> {
                            publicationMapper.updateCategoryEntity(
                                    existingCategory,
                                    catDto
                            );
                            return existingCategory;
                        })
                        .orElseGet(() -> {
                            Category newCategory =
                                    publicationMapper.toCategoryEntity(catDto);
                            return categoryRepository.save(newCategory);
                        });

                categories.add(category);
            }

            publicationRepository.findByFullTextUrl(dto.fullTextUrl())
                    .ifPresentOrElse(
                            existingPublication -> {
                                publicationMapper.updatePublicationEntity(
                                        existingPublication,
                                        dto,
                                        author,
                                        categories
                                );
                                log.info(
                                        "Обновлена публикация: {}",
                                        dto.fullTextUrl()
                                );
                            },
                            () -> {
                                Publication newPublication =
                                        publicationMapper.toPublicationEntity(
                                                dto,
                                                author,
                                                categories
                                        );
                                publicationRepository.save(newPublication);

                                log.info(
                                        "Добавлена новая публикация: {}",
                                        dto.fullTextUrl()
                                );
                            }
                    );

            transaction.commit();

        } catch (Exception e) {
            if (transaction != null && transaction.isActive()) {
                try {
                    transaction.rollback();
                } catch (Exception rollbackException) {
                    log.error("Ошибка при откате транзакции", rollbackException);
                }
            }

            log.error(
                    "Ошибка при синхронизации статьи [{}]: {}",
                    dto.fullTextUrl(),
                    e.getMessage(),
                    e
            );
        }
    }
}
