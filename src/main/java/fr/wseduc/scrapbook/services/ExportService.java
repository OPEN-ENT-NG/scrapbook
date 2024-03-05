package fr.wseduc.scrapbook.services;

import io.vertx.core.Future;
import org.entcore.common.user.UserInfos;

public interface ExportService {
    /**
     *
     * @param resourceId
     * @param resourceName
     * @param exportPath
     * @param userInfos
     * @param language
     * @param host
     * @return a Future<ExportResult> containing the status of export and the path to the ZIP file.
     */
    Future<ExportResult> exportHtml(String resourceId, String resourceName, String exportPath, UserInfos userInfos, String language, String host);
}
