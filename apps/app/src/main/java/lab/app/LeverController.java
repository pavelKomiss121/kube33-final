package lab.app;

import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * «Рычаги» для опытов с JVM в контейнере (KUBE-04): показать, что JVM видит снаружи, занять
 * память кучи, нагрузить процессор. Дальше сюда добавляются рычаги для проб, падения и
 * медленных запросов.
 */
@RestController
@RequestMapping("/lever")
class LeverController {

  private static final String TEXT = "text/plain;charset=UTF-8";
  private static final long MB = 1024 * 1024;
  private static final int CHUNK_KB = 256;

  private final List<byte[]> held = new ArrayList<>();

  /** Что JVM знает о себе и о контейнере: куча, ядра, сборщик, память процесса, лимиты cgroup. */
  @GetMapping(value = "/info", produces = TEXT)
  String info() {
    Runtime runtime = Runtime.getRuntime();
    String collectors =
        ManagementFactory.getGarbageCollectorMXBeans().stream()
            .map(GarbageCollectorMXBean::getName)
            .collect(Collectors.joining(", "));
    StringBuilder out = new StringBuilder();
    line(out, "processors", runtime.availableProcessors());
    line(out, "gc", collectors);
    line(out, "heapMaxMb", runtime.maxMemory() / MB);
    line(out, "heapUsedMb", (runtime.totalMemory() - runtime.freeMemory()) / MB);
    line(out, "heapHeldMb", heldMb());
    line(out, "nonHeapUsedMb", ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage().getUsed() / MB);
    line(out, "threads", ManagementFactory.getThreadMXBean().getThreadCount());
    line(out, "rssMb", rssMb());
    line(out, "cgroupMemLimitMb", cgroupMb("memory.max"));
    line(out, "cgroupMemUsedMb", cgroupMb("memory.current"));
    line(out, "cpuMax", read("/sys/fs/cgroup/cpu.max"));
    line(out, "throttledPeriods", statValue("/sys/fs/cgroup/cpu.stat", "nr_throttled"));
    return out.toString();
  }

  /** Занимает в куче mb мегабайт и держит их. Не хватит кучи — OutOfMemoryError в этом запросе. */
  @GetMapping(value = "/heap", produces = TEXT)
  String heap(@RequestParam int mb) {
    int chunks = mb * 1024 / CHUNK_KB;
    for (int i = 0; i < chunks; i++) {
      byte[] chunk = new byte[CHUNK_KB * 1024];
      // Запись в массив гарантирует, что страницы памяти реально заняты процессом.
      Arrays.fill(chunk, (byte) 1);
      synchronized (held) {
        held.add(chunk);
      }
    }
    return "heapHeldMb=" + heldMb() + "\n";
  }

  /** Отпускает всё, что занял /lever/heap. */
  @GetMapping(value = "/release", produces = TEXT)
  String release() {
    synchronized (held) {
      held.clear();
    }
    System.gc();
    return "heapHeldMb=" + heldMb() + "\n";
  }

  /**
   * Нагружает процессор: каждый из threads потоков делает work миллионов шагов арифметики.
   * Возвращает время на часах и время, реально потраченное на процессоре. Если процессор
   * ограничен, время на часах больше процессорного.
   */
  @GetMapping(value = "/cpu", produces = TEXT)
  String cpu(
      @RequestParam(defaultValue = "1") int threads,
      @RequestParam(defaultValue = "300") int work)
      throws Exception {
    ThreadMXBean bean = ManagementFactory.getThreadMXBean();
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    try {
      long started = System.nanoTime();
      List<Future<Long>> tasks = new ArrayList<>();
      for (int i = 0; i < threads; i++) {
        tasks.add(
            pool.submit(
                () -> {
                  burn(work * 1_000_000L);
                  return bean.getCurrentThreadCpuTime();
                }));
      }
      long cpuNanos = 0;
      for (Future<Long> task : tasks) {
        cpuNanos += task.get();
      }
      long wallMs = (System.nanoTime() - started) / 1_000_000;
      return "threads=" + threads + " wallMs=" + wallMs + " cpuMs=" + cpuNanos / 1_000_000 + "\n";
    } finally {
      pool.shutdownNow();
    }
  }

  private static long burn(long steps) {
    long x = 1;
    for (long i = 0; i < steps; i++) {
      x = x * 6364136223846793005L + 1442695040888963407L;
    }
    return x;
  }

  private long heldMb() {
    synchronized (held) {
      return (long) held.size() * CHUNK_KB / 1024;
    }
  }

  private static void line(StringBuilder out, String name, Object value) {
    out.append(name).append('=').append(value).append('\n');
  }

  /** Память процесса целиком (RSS) из /proc: куча, метаданные классов, потоки, код, всё вместе. */
  private static String rssMb() {
    String value = statValue("/proc/self/status", "VmRSS:");
    return value.matches("\\d+") ? String.valueOf(Long.parseLong(value) / 1024) : value;
  }

  private static String cgroupMb(String file) {
    String value = read("/sys/fs/cgroup/" + file);
    return value.matches("\\d+") ? String.valueOf(Long.parseLong(value) / MB) : value;
  }

  private static String statValue(String file, String key) {
    String text = read(file);
    for (String row : text.split("\n")) {
      String[] parts = row.trim().split("\\s+");
      if (parts.length >= 2 && parts[0].equals(key)) {
        return parts[1];
      }
    }
    return "n/a";
  }

  private static String read(String file) {
    try {
      return Files.readString(Path.of(file)).strip();
    } catch (IOException e) {
      return "n/a";
    }
  }
}
