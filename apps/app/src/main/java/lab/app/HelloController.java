package lab.app;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Тот же ответ, что у lab.hello.WebApp: номер посетителя и имя хоста. В Docker имя хоста — ID
 * контейнера, в Kubernetes будет имя пода. Версия приходит из переменной окружения APP_VERSION.
 */
@RestController
class HelloController {

  private final AtomicInteger visitors = new AtomicInteger();
  private final String host = hostName();
  private final String version;

  HelloController(@Value("${app.version:dev}") String version) {
    this.version = version;
  }

  @GetMapping(value = "/", produces = "text/plain;charset=UTF-8")
  String hello() {
    return "HELLO! Visitor #" + visitors.incrementAndGet() + " on " + host
        + " (app " + version + ")\n";
  }

  private static String hostName() {
    try {
      return InetAddress.getLocalHost().getHostName();
    } catch (UnknownHostException e) {
      return "unknown";
    }
  }
}
