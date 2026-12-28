package ru.habr.hibernate.example.parser;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
public class RealHabrParser implements HabrParser {

    private static final String BASE_URL = "https://habr.com";
    private static final String ARTICLES_URL = BASE_URL + "/ru/articles/";
    private static final String USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/131.0 Safari/537.36";

    private static final int MAX_ARTICLES = 10;
    private static final int TIMEOUT = 15000;

    private static final Pattern ARTICLE_PATH =
            Pattern.compile(".*/(?:articles|post)/\\d+/?");

    private static final Pattern USER_PATH =
            Pattern.compile("/users/([^/]+)/?");

    private static final Pattern READING_TIME =
            Pattern.compile("(?iu)(\\d+)\\s*(?:мин(?:ут[аы]?)?|min(?:ute)?s?)");

    private static final Pattern COUNT_PATTERN =
            Pattern.compile("(-?\\d+(?:[.,]\\d+)?)\\s*(тыс\\.?|млн\\.?|к|k|m)?",
                    Pattern.CASE_INSENSITIVE);

    private final Map<String, ParsedPublicationDto.ParsedAuthorDto> authorCache =
            new ConcurrentHashMap<>();

    @Override
    public List<ParsedPublicationDto> parseArticles() {
        try {
            log.info("Начало парсинга Habr: {}", ARTICLES_URL);

	    authorCache.clear();

            Document document = fetchDocument(ARTICLES_URL);
            List<ArticleData> articleData = parseArticleCards(document);

            List<ParsedPublicationDto> articles = new ArrayList<>();

            for (ArticleData data : articleData) {
                ParsedPublicationDto.ParsedAuthorDto author =
                        authorCache.computeIfAbsent(
                                data.authorNickname(),
                                key -> loadAuthor(
                                        data.authorNickname(),
                                        data.authorName(),
                                        data.authorProfileUrl()
                                )
                        );

                articles.add(toDto(data, author));
            }

            log.info("Парсер Habr получил {} статей", articles.size());

            return articles;

        } catch (IOException e) {
            log.error("Не удалось загрузить ленту Habr", e);
            throw new IllegalStateException("Ошибка загрузки Habr", e);
        }
    }

    List<ParsedPublicationDto> parseHtml(String html) {
        Document document = Jsoup.parse(html, ARTICLES_URL);

        List<ParsedPublicationDto> articles = new ArrayList<>();

        for (ArticleData data : parseArticleCards(document)) {
            ParsedPublicationDto.ParsedAuthorDto author =
                    new ParsedPublicationDto.ParsedAuthorDto(
                            data.authorNickname(),
                            data.authorName(),
                            null,
                            null
                    );

            articles.add(toDto(data, author));
        }

        return articles;
    }

    private Document fetchDocument(String url) throws IOException {
        return Jsoup.connect(url)
                .userAgent(USER_AGENT)
                .referrer(BASE_URL + "/")
                .header("Accept-Language", "ru-RU,ru;q=0.9")
                .timeout(TIMEOUT)
                .get();
    }

    private List<ArticleData> parseArticleCards(Document document) {
        Elements cards = document.select(".tm-article-snippet");

        if (cards.isEmpty()) {
            cards = document.select("article.tm-articles-list__item");
        }

        if (cards.isEmpty()) {
            cards = document.select("article");
        }

        Map<String, ArticleData> articles = new LinkedHashMap<>();

        for (Element card : cards) {
            Element titleLink = findTitleLink(card);

            if (titleLink == null) {
                continue;
            }

            String fullTextUrl = normalizeUrl(titleLink);

            if (fullTextUrl == null || articles.containsKey(fullTextUrl)) {
                continue;
            }

            String title = titleLink.text().trim();

            Element authorElement = card.selectFirst(
                    "a.tm-user-info__username, a[href*='/users/']"
            );

            if (title.isBlank() || authorElement == null) {
                continue;
            }

            String authorProfileUrl = normalizeUrl(authorElement);

            String authorNickname = extractNickname(
                    authorProfileUrl,
                    authorElement.text()
            );

            if (authorNickname.isBlank()) {
                continue;
            }

            String authorName = firstText(
                    card,
                    ".tm-user-info__user",
                    ".tm-user-info__username"
            );

            if (authorName == null) {
                authorName = authorNickname;
            }

            List<ParsedPublicationDto.ParsedCategoryDto> categories =
                    extractCategories(card);

            ArticleData data = new ArticleData(
                    title,
                    parsePublishedAt(card),
                    parseReadingTime(card.text()),
                    parseViews(card),
                    extractPreview(card),
                    extractImage(card),
                    fullTextUrl,
                    authorNickname,
                    authorName,
                    authorProfileUrl,
                    categories
            );

            articles.put(fullTextUrl, data);

            if (articles.size() >= MAX_ARTICLES) {
                break;
            }
        }

        return new ArrayList<>(articles.values());
    }

    private Element findTitleLink(Element card) {
        Elements links = card.select(
                "a.tm-title__link, a.tm-article-snippet__title-link, " +
                        "a[href*='/articles/'], a[href*='/post/']"
        );

        for (Element link : links) {
            String url = normalizeUrl(link);

            if (url != null && isArticleUrl(url)) {
                return link;
            }
        }

        return null;
    }

    private boolean isArticleUrl(String url) {
        try {
            String path = URI.create(url).getPath();
            return path != null && ARTICLE_PATH.matcher(path).matches();
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private String normalizeUrl(Element element) {
        String href = element.absUrl("href");

        if (href.isBlank()) {
            href = absoluteUrl(element.attr("href"));
        }

        if (href == null || href.isBlank()) {
            return null;
        }

        return href.split("[?#]", 2)[0];
    }

    private String absoluteUrl(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }

        try {
            return URI.create(BASE_URL).resolve(url).toString();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String extractNickname(String profileUrl, String fallback) {
        if (profileUrl != null) {
            try {
                String path = URI.create(profileUrl).getPath();
                Matcher matcher = USER_PATH.matcher(path);

                if (matcher.find()) {
                    return matcher.group(1);
                }
            } catch (IllegalArgumentException ignored) {
            }
        }

        return fallback == null ? "" : fallback.trim();
    }

    private LocalDateTime parsePublishedAt(Element card) {
        Element time = card.selectFirst("time[datetime], time[data-time_published]");

        if (time == null) {
            time = card.selectFirst("span.post__time[data-time_published]");
        }

        if (time == null) {
            return null;
        }

        String value = time.hasAttr("datetime")
                ? time.attr("datetime")
                : time.attr("data-time_published");

        try {
            return OffsetDateTime.parse(value).toLocalDateTime();
        } catch (Exception ignored) {
        }

        try {
            return LocalDateTime.parse(value);
        } catch (Exception ignored) {
        }

        try {
            long timestamp = Long.parseLong(value);

            if (timestamp < 100000000000L) {
                return LocalDateTime.ofInstant(
                        Instant.ofEpochSecond(timestamp),
                        java.time.ZoneId.systemDefault()
                );
            }

            return LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(timestamp),
                    java.time.ZoneId.systemDefault()
            );
        } catch (Exception ignored) {
        }

        return null;
    }

    private Integer parseReadingTime(String text) {
        Matcher matcher = READING_TIME.matcher(text);

        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }

        return null;
    }

    private Integer parseViews(Element card) {
        for (Element value : card.select(
                ".tm-icon-counter__value, .post-stats__views-count"
        )) {
            Element parent = value.parent();

            String attributes = value.attr("title") + " "
                    + value.attr("aria-label") + " "
                    + (parent == null ? "" : parent.attr("title")) + " "
                    + (parent == null ? "" : parent.attr("aria-label"));

            if (attributes.toLowerCase().contains("просмотр")) {
                return parseCount(value.text());
            }
        }

        Element value = card.selectFirst(
                ".tm-icon-counter__value, .post-stats__views-count"
        );

        return value == null ? null : parseCount(value.text());
    }

    private Integer parseCount(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String normalized = value
                .replace("\u00A0", "")
                .replace(" ", "")
                .replace(",", ".")
                .toLowerCase();

        Matcher matcher = COUNT_PATTERN.matcher(normalized);

        if (!matcher.find()) {
            return null;
        }

        try {
            BigDecimal number = new BigDecimal(matcher.group(1));
            String suffix = matcher.group(2);

            if (suffix != null) {
                if (suffix.equals("k") || suffix.equals("к")
                        || suffix.startsWith("тыс")) {
                    number = number.multiply(BigDecimal.valueOf(1000));
                } else if (suffix.equals("m") || suffix.startsWith("млн")) {
                    number = number.multiply(BigDecimal.valueOf(1000000));
                }
            }

            return number.intValue();

        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String extractPreview(Element card) {
        return firstText(
                card,
                ".article-formatted-body",
                ".tm-article-snippet__lead",
                ".tm-article-snippet__content",
                ".tm-article-snippet__text"
        );
    }

    private String extractImage(Element card) {
        Element image = card.selectFirst(
                ".tm-article-snippet__cover img, " +
                        "img[src*='habrastorage'], " +
                        "img[data-src*='habrastorage']"
        );

        if (image == null) {
            for (Element candidate : card.select("img")) {
                String source = getImageSource(candidate);

                if (!source.isBlank()
                        && !source.contains("avatar")
                        && !source.contains("/avatars/")) {
                    image = candidate;
                    break;
                }
            }
        }

        if (image == null) {
            return null;
        }

        String source = getImageSource(image);

        return absoluteUrl(source);
    }

    private String getImageSource(Element image) {
        for (String attribute : List.of(
                "src",
                "data-src",
                "data-original",
                "srcset"
        )) {
            String value = image.attr(attribute);

            if (!value.isBlank()) {
                if (attribute.equals("srcset")) {
                    value = value.split(",")[0].trim().split("\\s+")[0];
                }

                return value;
            }
        }

        return "";
    }

    private List<ParsedPublicationDto.ParsedCategoryDto> extractCategories(
            Element card
    ) {
        Map<String, ParsedPublicationDto.ParsedCategoryDto> categories =
                new LinkedHashMap<>();

        for (Element link : card.select("a[href*='/hubs/']")) {
            String title = link.text().trim();
            String url = normalizeUrl(link);

            if (title.isBlank() || url == null) {
                continue;
            }

            String path = URI.create(url).getPath();
            String[] parts = path.split("/");

            String slug = parts[parts.length - 1];

            if (!slug.isBlank()) {
                categories.putIfAbsent(
                        slug,
                        new ParsedPublicationDto.ParsedCategoryDto(
                                slug,
                                title
                        )
                );
            }
        }

        return new ArrayList<>(categories.values());
    }

    private ParsedPublicationDto.ParsedAuthorDto loadAuthor(
            String nickname,
            String fallbackName,
            String profileUrl
    ) {
        ParsedPublicationDto.ParsedAuthorDto fallback =
                new ParsedPublicationDto.ParsedAuthorDto(
                        nickname,
                        fallbackName,
                        null,
                        null
                );

        if (profileUrl == null || !profileUrl.contains("/users/")) {
            return fallback;
        }

        try {
            Document profile = fetchDocument(profileUrl);

            String name = firstText(
                    profile,
                    ".tm-user-card__name",
                    ".tm-user-info__user",
                    "h1"
            );

            if (name == null || name.isBlank()) {
                name = fallbackName;
            }

            String ratingValue = extractMetric(profile, "Рейтинг");
            String followersValue = extractMetric(profile, "Подписчики");

            BigDecimal rating = parseDecimal(ratingValue);
            Integer followers = parseCount(followersValue);

            return new ParsedPublicationDto.ParsedAuthorDto(
                    nickname,
                    name,
                    rating,
                    followers
            );

        } catch (IOException e) {
            log.warn(
                    "Не удалось загрузить профиль автора {}: {}",
                    nickname,
                    e.getMessage()
            );

            return fallback;
        }
    }

    private String extractMetric(Document document, String label) {
        String text = document.text().replace('\u00A0', ' ');

        String number = "(-?\\d+(?:[\\s]\\d{3})*(?:[.,]\\d+)?)";

        Pattern beforeLabel = Pattern.compile(
                number + "\\s*" + Pattern.quote(label),
                Pattern.CASE_INSENSITIVE
        );

        Matcher before = beforeLabel.matcher(text);

        if (before.find()) {
            return before.group(1).trim();
        }

        Pattern afterLabel = Pattern.compile(
                Pattern.quote(label) + "\\s*:?\\s*" + number,
                Pattern.CASE_INSENSITIVE
        );

        Matcher after = afterLabel.matcher(text);

        if (after.find()) {
            return after.group(1).trim();
        }

        return null;
    }

    private BigDecimal parseDecimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            Matcher matcher = Pattern.compile("-?\\d+(?:[.,]\\d+)?")
                    .matcher(value.replace(" ", ""));

            if (matcher.find()) {
                return new BigDecimal(matcher.group().replace(",", "."));
            }
        } catch (NumberFormatException ignored) {
        }

        return null;
    }

    private String firstText(Element root, String... selectors) {
        for (String selector : selectors) {
            Element element = root.selectFirst(selector);

            if (element != null && !element.text().isBlank()) {
                return element.text().trim();
            }
        }

        return null;
    }

    private ParsedPublicationDto toDto(
            ArticleData data,
            ParsedPublicationDto.ParsedAuthorDto author
    ) {
        return new ParsedPublicationDto(
                data.title(),
                data.publishedAt(),
                data.readingTime(),
                data.viewsCount(),
                data.previewText(),
                data.imageUrl(),
                data.fullTextUrl(),
                author,
                data.categories()
        );
    }

    private record ArticleData(
            String title,
            LocalDateTime publishedAt,
            Integer readingTime,
            Integer viewsCount,
            String previewText,
            String imageUrl,
            String fullTextUrl,
            String authorNickname,
            String authorName,
            String authorProfileUrl,
            List<ParsedPublicationDto.ParsedCategoryDto> categories
    ) {
    }
}
