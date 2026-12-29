# HibernateHabr

Приложение для получения публикаций с сайта Habr и сохранения их в базу данных с помощью Hibernate ORM.

## Используемые технологии

- Java 25+
- Maven
- Hibernate ORM
- H2 Database
- Jsoup
- Lombok
- JUnit 5
- Mockito
- JaCoCo
- Logback

## Возможности приложения

- Получение публикаций с Habr.
- Извлечение заголовков, дат публикации, авторов и количества просмотров.
- Сохранение публикаций, авторов и категорий в базе данных.
- Обновление публикаций без создания дубликатов.
- Периодическая синхронизация.
- Раздельное логирование обычных сообщений и ошибок.

## Структура проекта

```text
HibernateHabr/
├── src/
│   ├── main/
│   │   ├── java/ru/habr/hibernate/example/
│   │   │   ├── entity/
│   │   │   ├── repository/
│   │   │   ├── dto/
│   │   │   ├── mapper/
│   │   │   ├── service/
│   │   │   ├── parser/
│   │   │   ├── scheduler/
│   │   │   ├── app/\n│   │   │   │   └── HabrApplication.java
│   │   │   └── Main.java
│   │   └── resources/
│   └── test/
│       ├── java/ru/habr/hibernate/example/
│       │   ├── mapper/
│       │   ├── service/
│       │   ├── integration/
│       │   ├── parser/
│       │   └── scheduler/
│       └── resources/
├── pom.xml
└── README.md
```

## Сборка и запуск

Запуск тестов:

```bash
mvn clean test
```

Полная сборка с отчётом JaCoCo:

```bash
mvn clean verify
```

Подготовка к запуску:

```bash
mvn clean package
mvn -q dependency:build-classpath -Dmdep.outputFile=target/classpath.txt
```

Запуск с реальным парсером:

```bash
java -cp "target/classes:$(cat target/classpath.txt)" ru.habr.hibernate.example.Main
```

Запуск с имитационным парсером:

```bash
java -cp "target/classes:$(cat target/classpath.txt)" ru.habr.hibernate.example.Main --mock
```

Реальный парсер выполняет синхронизацию с интервалом 300 секунд. Имитационный парсер использует интервал 10 секунд.

## База данных

Используется H2 в режиме хранения в памяти.

Веб-консоль: http://localhost:8082

- JDBC URL: `jdbc:h2:mem:habrdb;DB_CLOSE_DELAY=-1`
- User: `user`
- Password: `user`

База создаётся при запуске и удаляется при остановке приложения.

## Логирование

Журналы находятся в каталоге `logs`:

- `normal.log` — обычные сообщения.
- `errors.log` — сообщения об ошибках.

## Тестирование

| Пакет | Назначение |
|---|---|
| mapper | Проверка создания и обновления сущностей |
| service | Проверка синхронизации и транзакций |
| integration | Проверка работы с H2 |
| parser | Проверка разбора HTML-страниц |
| scheduler | Проверка периодического выполнения задач |

Все тесты запускаются командой:

```bash
mvn clean test
```

Подробные сценарии описаны в README-файлах соответствующих пакетов.

## Отчёт JaCoCo

После выполнения `mvn clean verify` отчёт находится в:

`target/site/jacoco/index.html`

## Результаты покрытия тестами

По результатам проверки JaCoCo получены следующие показатели:

| Показатель | Результат |
|---|---:|
| Покрытие инструкций | 59% |
| Покрытие строк кода | 57% |
| Покрытие ветвлений | 42% |

Наиболее высокие показатели покрытия:
- DTO — 100%.
- Mapper — 97%.
- Service — 94%.
- Scheduler — 77%.

Всего выполнено 13 тестов, все тесты завершились успешно.

Подробный отчёт находится в `target/site/jacoco/index.html`.
