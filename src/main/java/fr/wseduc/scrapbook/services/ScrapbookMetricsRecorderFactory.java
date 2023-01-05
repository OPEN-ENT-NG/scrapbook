package fr.wseduc.scrapbook.services;

import fr.wseduc.scrapbook.services.impl.MicrometerScrapbookMetricsRecorder;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonObject;
import io.vertx.core.metrics.MetricsOptions;

/**
 * Creates the singleton that will record metrics of the scrapbook plugin.
 * So far, it only handles MicroMeter implementation. If metricsOptions are not
 * configured then it creates a dummy recorder that records nothing.
 */
public class ScrapbookMetricsRecorderFactory {
    private static MetricsOptions metricsOptions;
    private static ScrapbookMetricsRecorder scrapbookMetricsRecorder;
    private static JsonObject config;
    public static void init(final Vertx vertx, final JsonObject config){
        ScrapbookMetricsRecorderFactory.config = config;
        if(config.getJsonObject("metricsOptions") == null) {
            final String metricsOptions = (String) vertx.sharedData().getLocalMap("server").get("metricsOptions");
            if(metricsOptions == null){
                ScrapbookMetricsRecorderFactory.metricsOptions = new MetricsOptions().setEnabled(false);
            }else{
                ScrapbookMetricsRecorderFactory.metricsOptions = new MetricsOptions(new JsonObject(metricsOptions));
            }
        } else {
            metricsOptions = new MetricsOptions(config.getJsonObject("metricsOptions"));
        }
    }

    /**
     * @return The backend to record metrics. If metricsOptions is defined in the configuration then the backend used
     * is MicroMeter. Otherwise a dummy registrar is returned and it collects nothing.
     */
    public static ScrapbookMetricsRecorder getRecorder() {
        if(scrapbookMetricsRecorder == null) {
            if(metricsOptions == null) {
                throw new IllegalStateException("ingest.job.metricsrecorder.factory.not.set");
            }
            if(metricsOptions.isEnabled()) {
                scrapbookMetricsRecorder = new MicrometerScrapbookMetricsRecorder(MicrometerScrapbookMetricsRecorder.Configuration.fromJson(config));
            } else {
                scrapbookMetricsRecorder = new ScrapbookMetricsRecorder.NoopRecorder();
            }
        }
        return scrapbookMetricsRecorder;
    }
}
