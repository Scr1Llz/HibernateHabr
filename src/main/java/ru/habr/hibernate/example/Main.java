package ru.habr.hibernate.example;

import lombok.extern.slf4j.Slf4j;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;

@Slf4j
public class Main {

    public static void main(String[] args) {

        log.info("Запуск приложения");

        try (SessionFactory sessionFactory =
                     new Configuration()
                             .configure()
                             .buildSessionFactory()) {

            Session session = sessionFactory.getCurrentSession();
            Transaction transaction = session.beginTransaction();

            try {
                Integer result = session.createNativeQuery(
                        "SELECT 1",
                        Integer.class
                ).getSingleResult();

                transaction.commit();

                log.info("Успех! Связь с БД установлена. Ответ: {}", result);

            } catch (Exception e) {
                if (transaction.isActive()) {
                    transaction.rollback();
                }

                throw e;
            }

        } catch (Exception e) {
            log.error("Ошибка подключения к БД", e);
        }
    }
}
