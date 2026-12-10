package lab.app;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * «Рычаги» KUBE-05: остановка и здоровье. Медленный запрос (чтобы застать его остановкой),
 * выход с заданным кодом, «заболеть» и «выздороветь» (меняет ответ /actuator/health).
 */
@RestController
@RequestMapping("/lever")
class StopLeverController {

  private static final String TEXT = "text/plain;charset=UTF-8";
  private static final Logger log = LoggerFactory.getLogger(StopLeverController.class);

  private final LeverHealth health;

  StopLeverController(LeverHealth health) {
    this.health = health;
  }

  /** Отвечает через ms миллисекунд: так выглядит запрос, который ещё выполняется при остановке. */
  @GetMapping(value = "/slow", produces = TEXT)
  String slow(@RequestParam(defaultValue = "5000") long ms) throws InterruptedException {
    log.info("slow request started, will take {} ms", ms);
    Thread.sleep(ms);
    log.info("slow request finished after {} ms", ms);
    return "slow request done in " + ms + " ms\n";
  }

  /** Завершает процесс с кодом code через 0,2 с (чтобы успеть ответить). */
  @GetMapping(value = "/exit", produces = TEXT)
  String exit(@RequestParam(defaultValue = "1") int code) {
    log.info("exit requested with code {}", code);
    Thread exiter =
        new Thread(
            () -> {
              try {
                Thread.sleep(200);
              } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
              }
              System.exit(code);
            });
    exiter.start();
    return "exiting with code " + code + "\n";
  }

  /** Приложение «заболело»: /actuator/health начинает отвечать 503 DOWN. Процесс работает. */
  @GetMapping(value = "/sick", produces = TEXT)
  String sick() {
    health.sick.set(true);
    log.warn("lever: health is DOWN now");
    return "health=DOWN\n";
  }

  /** Приложение «выздоровело»: /actuator/health снова 200 UP. */
  @GetMapping(value = "/well", produces = TEXT)
  String well() {
    health.sick.set(false);
    log.info("lever: health is UP again");
    return "health=UP\n";
  }

  /**
   * Вызывается, когда Spring закрывает приложение: здесь настоящий сервис закрыл бы пул
   * соединений с БД, дописал бы сообщения в Kafka. При SIGKILL этой строки в журнале нет.
   */
  @PreDestroy
  void bye() {
    log.info("lever: beans are closing, resources released");
  }

  /** Своя проверка здоровья: DOWN, пока включён рычаг /lever/sick. */
  @Component("lever")
  static class LeverHealth implements HealthIndicator {

    final AtomicBoolean sick = new AtomicBoolean();

    @Override
    public Health health() {
      return sick.get() ? Health.down().withDetail("lever", "sick").build() : Health.up().build();
    }
  }
}
