package fr.wseduc.scrapbook.services;

import fr.wseduc.webutils.Either;
import io.vertx.core.Handler;
import io.vertx.core.json.JsonObject;

public interface FolderService {
    public void deleteFolder(String id, Handler<Either<String, JsonObject>> handler);
}