package lab.app;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** KUBE-13: доказывает чтение Secret через configtree, не возвращая его значение. */
@RestController
class ConfigController {
  private final boolean tokenConfigured;

  ConfigController(@Value("${lab.token:}") String token) {
    this.tokenConfigured = !token.isBlank();
  }

  @GetMapping("/config")
  Map<String, Boolean> config() {
    return Map.of("tokenConfigured", tokenConfigured);
  }
}
