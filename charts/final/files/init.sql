-- KUBE-06: схема базы лаборатории.
-- PostgreSQL выполняет файлы из /docker-entrypoint-initdb.d только при ПЕРВОМ запуске,
-- когда каталог данных пуст. На томе с данными этот файл не читается вообще.

CREATE TABLE visits (
    id   bigserial   PRIMARY KEY,
    host text        NOT NULL,
    at   timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE greetings (
                           text text NOT NULL
);

INSERT INTO greetings (text) VALUES
                                 ('Hello from PostgreSQL!'),
                                 ('Greetings from the volume!');

-- Имитация долгой инициализации. В настоящих проектах здесь загрузка дампа или справочников,
-- и она идёт от секунд до минут. Без этой строки база на быстром компьютере готова за ~2 с,
-- раньше, чем стартует Spring, и гонка из шага 6 урока случается не всегда.
SELECT pg_sleep(5);
