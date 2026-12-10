package lab.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot-приложение лаборатории (с KUBE-02).
 *
 * <p>В KUBE-02 приложение умеет два ответа: GET / (номер посетителя, имя хоста, версия) и
 * GET /actuator/health. Дальше сюда добавляются «рычаги» для опытов: память, CPU, медленные
 * запросы, падение, пробы (KUBE-04 и дальше) и PostgreSQL (KUBE-06).
 *
 * <p>KUBE-06: стандартная автонастройка базы выключена (excludeName). Без адреса базы она
 * не дала бы приложению запуститься, а в уроках до KUBE-06 и в Kubernetes-модулях приложение
 * работает без базы. Базу подключает DbConfig, когда задан spring.datasource.url.
 */
@SpringBootApplication(
    excludeName = "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
public class App {

  public static void main(String[] args) {
    SpringApplication.run(App.class, args);
  }
}
