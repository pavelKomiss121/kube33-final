package lab.app;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Тесты для конвейера CI (KUBE-08): их запускает job test в GitHub Actions перед сборкой образа.
 * Ответ проверяем по частям, которые не зависят от приветствия, — его можно менять.
 */
class HelloControllerTest {

  @Test
  void countsVisitors() {
    HelloController controller = new HelloController("test");

    assertTrue(controller.hello().contains("Visitor #1"));
    assertTrue(controller.hello().contains("Visitor #2"));
  }

  @Test
  void showsVersion() {
    HelloController controller = new HelloController("2.0");

    assertTrue(controller.hello().contains("(app 2.0)"));
  }
}
