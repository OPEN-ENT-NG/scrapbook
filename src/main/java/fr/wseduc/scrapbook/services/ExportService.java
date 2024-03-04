package fr.wseduc.scrapbook.services;

import io.vertx.core.Future;
import io.vertx.core.json.JsonArray;

public interface ExportService {
    /**
     *
     * @param resourceId
     * @param resourceName
     * @param exportPath
     * @param userId
     * @param language
     * @param host
     * @return a Future<ExportResult> containing the status of export and the path to the ZIP file.
     */
    Future<ExportResult> exportHtml(String resourceId, String resourceName, String exportPath, String userId, JsonArray groupIds, String language, String host);
}
