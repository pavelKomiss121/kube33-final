package lab.app;

import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * KUBE-06: подключение к PostgreSQL. Работает, только если задан адрес базы
 * spring.datasource.url (в Docker — переменная окружения SPRING_DATASOURCE_URL).
 * Без него приложение ведёт себя как раньше, а /db/* отвечают 503.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty("spring.datasource.url")
@EnableConfigurationProperties(DataSourceProperties.class)
class DbConfig {

  private static final Logger log = LoggerFactory.getLogger(DbConfig.class);

  /** Пул соединений Hikari с адресом, логином и паролем из spring.datasource.*. */
  @Bean
  HikariDataSource dataSource(DataSourceProperties properties) {
    return properties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
  }

  /**
   * Проверка при старте: приложение сразу идёт в базу и читает таблицу visits. Так же ведут
   * себя настоящие сервисы: Liquibase/Flyway накатывают миграции, Hibernate сверяет схему.
   * Нет базы или таблицы — приложение не запускается (код выхода 1), и это видно сразу,
   * а не на первом запросе пользователя.
   */
  @Bean
  ApplicationRunner dbStartupCheck(JdbcTemplate jdbc, DataSourceProperties properties) {
    return args -> {
      Long visits = jdbc.queryForObject("SELECT count(*) FROM visits", Long.class);
      log.info("db: connected to {}, table visits has {} rows", properties.getUrl(), visits);
    };
  }
}
