package lab.app;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/metrics-demo")
@ConditionalOnProperty(name = "lab.metrics-demo.enabled", havingValue = "true")
class MetricsDemoController {
    private static final Logger log = LoggerFactory.getLogger(MetricsDemoController.class);

    private final AtomicInteger queueDepth = new AtomicInteger();
    // Намеренно ошибочный снимок. Поле держит сильную ссылку, чтобы отделить ошибку от GC.
    private final Double frozenSnapshot = Double.valueOf(queueDepth.get());
    private AtomicInteger weakQueue = new AtomicInteger(7);

    MetricsDemoController(MeterRegistry registry) {
        Gauge.builder("lab.queue.depth", queueDepth, AtomicInteger::get).register(registry);
        Gauge.builder("lab.queue.snapshot", frozenSnapshot, Double::doubleValue).register(registry);
        Gauge.builder("lab.queue.weak", weakQueue, AtomicInteger::get).register(registry);
    }

    @PostMapping(value = "/queue", produces = "text/plain;charset=UTF-8")
    String queue(@RequestParam("size") int size) {
        if (size < 0 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "size must be 0..100");
        }
        queueDepth.set(size);
        log.info("queue size changed to {}", size);
        return "queue=" + queueDepth.get() + "\n";
    }

    // Только для отдельного опыта с временем жизни объекта.
    @PostMapping(value = "/drop-weak", produces = "text/plain;charset=UTF-8")
    String dropWeak() {
        weakQueue = null;
        System.gc();
        return "weak owner released; GC requested\n";
    }
}