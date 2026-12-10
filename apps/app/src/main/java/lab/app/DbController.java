package lab.app;

import java.net.InetAddress;
import java.net.UnknownHostException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * KUBE-06: запросы к PostgreSQL. Счётчик посещений хранится в базе (переживает перезапуск
 * приложения, но не потерю тома), приветствие читается из таблицы, которую создаёт init.sql.
 */
@RestController
@RequestMapping("/db")
class DbController {

  private static final MediaType TEXT = MediaType.parseMediaType("text/plain;charset=UTF-8");

  // JdbcTemplate есть, только если база настроена (DbConfig). Иначе getIfAvailable() → null.
  private final ObjectProvider<JdbcTemplate> jdbc;
  private final String host = hostName();

  DbController(ObjectProvider<JdbcTemplate> jdbc) {
    this.jdbc = jdbc;
  }

  /** Записывает посещение в таблицу visits и возвращает, сколько их всего. */
  @GetMapping("/visit")
  ResponseEntity<String> visit() {
    JdbcTemplate db = jdbc.getIfAvailable();
    if (db == null) {
      return noDatabase();
    }
    try {
      db.update("INSERT INTO visits (host) VALUES (?)", host);
      Long count = db.queryForObject("SELECT count(*) FROM visits", Long.class);
      return text(HttpStatus.OK, "Visit #" + count + " stored in PostgreSQL (app on " + host + ")");
    } catch (DataAccessException e) {
      return failed(e);
    }
  }

  /** Случайное приветствие из таблицы greetings. */
  @GetMapping("/greeting")
  ResponseEntity<String> greeting() {
    JdbcTemplate db = jdbc.getIfAvailable();
    if (db == null) {
      return noDatabase();
    }
    try {
      String greeting =
          db.queryForObject("SELECT text FROM greetings ORDER BY random() LIMIT 1", String.class);
      return text(HttpStatus.OK, greeting);
    } catch (DataAccessException e) {
      return failed(e);
    }
  }

  private static ResponseEntity<String> noDatabase() {
    return text(
        HttpStatus.SERVICE_UNAVAILABLE, "no database configured: set SPRING_DATASOURCE_URL");
  }

  /** Ошибка базы — ответ 500 с её текстом, чтобы было видно причину прямо в curl. */
  private static ResponseEntity<String> failed(DataAccessException e) {
    return text(HttpStatus.INTERNAL_SERVER_ERROR, "database error: " + e.getMostSpecificCause().getMessage());
  }

  private static ResponseEntity<String> text(HttpStatus status, String body) {
    return ResponseEntity.status(status).contentType(TEXT).body(body + "\n");
  }

  private static String hostName() {
    try {
      return InetAddress.getLocalHost().getHostName();
    } catch (UnknownHostException e) {
      return "unknown";
    }
  }
}
