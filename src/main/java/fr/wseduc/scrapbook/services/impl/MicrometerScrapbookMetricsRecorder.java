package fr.wseduc.scrapbook.services.impl;

import fr.wseduc.scrapbook.services.ScrapbookMetricsRecorder;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.micrometer.core.instrument.MeterRegistry;
import io.vertx.micrometer.backends.BackendRegistries;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Counter;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;


public class MicrometerScrapbookMetricsRecorder implements ScrapbookMetricsRecorder {

    private final Counter endModificationAfterLockExpiredCounter;
    private final Counter keepAliveAfterLockExpiredCounter;
    private final Counter keepAliveCounter;
    private final Counter autoreleaseCounter;
    private final Timer lockLifespanTimer;
    private final Timer keepAliveLifespanTimer;
    private final Counter lockDeniedCounter;
    private final Counter inconsistencyCounter;

    public MicrometerScrapbookMetricsRecorder(final Configuration configuration) {
        final MeterRegistry registry = BackendRegistries.getDefaultNow();
        if (registry == null) {
            throw new IllegalStateException("micrometer.registries.empty");
        }
        endModificationAfterLockExpiredCounter = Counter.builder("scrapbook.lock.afterexpired.endmodification")
                .description("number of times a user ended modifications after the lock expired")
                .register(registry);
        keepAliveAfterLockExpiredCounter = Counter.builder("scrapbook.lock.afterexpired.keepalive")
                .description("number of times a user tried to keep an expired lock alive")
                .register(registry);
        keepAliveCounter = Counter.builder("scrapbook.lock.keepalive")
                .description("number of times a user kept a lock alive")
                .register(registry);
        autoreleaseCounter = Counter.builder("scrapbook.lock.autorelease")
                .description("number of times a lock was automatically released")
                .register(registry);
        lockDeniedCounter = Counter.builder("scrapbook.lock.denied")
                .description("number of times a lock was denied to a user")
                .register(registry);
        inconsistencyCounter = Counter.builder("scrapbook.inconsistency")
                .description("number of times a data inconsistency was encountered")
                .register(registry);
        final Timer.Builder lockLifespanTimerBuilder = Timer.builder("scrapbook.lock.time")
                .description("scrapbook lock lifespan in milliseconds");
        if(configuration.sla.isEmpty()) {
            lockLifespanTimerBuilder
                .publishPercentileHistogram()
                .maximumExpectedValue(Duration.ofMinutes(20L));
        } else {
            lockLifespanTimerBuilder.sla(configuration.sla.toArray(new Duration[0]));
        }
        lockLifespanTimer = lockLifespanTimerBuilder.register(registry);
        final Timer.Builder keepAliveLifespanTimerBuilder = Timer.builder("scrapbook.keepalive.time")
                .description("scrapbook keepalive lifespan");
        if(configuration.sla.isEmpty()) {
            keepAliveLifespanTimerBuilder
                    .publishPercentileHistogram()
                    .minimumExpectedValue(Duration.ofSeconds(5L))
                    .maximumExpectedValue(Duration.ofMinutes(20L));
        } else {
            keepAliveLifespanTimerBuilder.sla(configuration.sla.toArray(new Duration[0]));
        }
        keepAliveLifespanTimer = keepAliveLifespanTimerBuilder.register(registry);
    }

    @Override
    public void onEndModificationAfterLockExpired() {
        endModificationAfterLockExpiredCounter.increment();
    }

    @Override
    public void onKeepAliveOnExpiredLock() {
        keepAliveAfterLockExpiredCounter.increment();
    }

    @Override
    public void onKeepAlive(final long lockLifeInMs) {
        keepAliveCounter.increment();
        keepAliveLifespanTimer.record(lockLifeInMs, TimeUnit.MILLISECONDS);
    }

    @Override
    public void onLockAutoRelease() {
        autoreleaseCounter.increment();
    }

    @Override
    public void onRemoveLock(long lockLifeSpan) {
        lockLifespanTimer.record(lockLifeSpan, TimeUnit.MILLISECONDS);
    }

    @Override
    public void onLockDenied() {
        lockDeniedCounter.increment();
    }

    @Override
    public void onDataInconsistency() {
        inconsistencyCounter.increment();
    }


    public static class Configuration {
        private final List<Duration> sla;

        public Configuration(List<Duration> sla) {
            this.sla = sla;
        }

        /**
         * <p>Creates the configuration of the metrics recorder based on the global configuration file.</p>
         * <p>
         *     It expects that the configuration contains a property <strong>metrics</strong> that contains the
         *     following fields :
         *     <ul>
         *         <li>sla, the desired buckets (in milliseconds) for the time of locks lifespan</li>
         *     </ul>
         * </p>
         * @param conf
         * @return
         */
        public static Configuration fromJson(final JsonObject conf) {
            final List<Duration> sla;
            if(conf == null || !conf.containsKey("metrics")) {
                sla = Collections.emptyList();
            } else {
                final JsonObject metrics = conf.getJsonObject("metrics");
                sla = metrics.getJsonArray("sla", new JsonArray()).stream()
                        .mapToInt(slaBucket -> (int)slaBucket)
                        .sorted()
                        .mapToObj(Duration::ofMillis)
                        .collect(Collectors.toList());
            }
            return new Configuration(sla);
        }
    }
}
