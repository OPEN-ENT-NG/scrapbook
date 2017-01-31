package fr.wseduc.scrapbook.services;

import fr.wseduc.webutils.Either;
import org.vertx.java.core.Handler;
import org.vertx.java.core.json.JsonObject;

public interface FolderService {
    public void deleteFolder(String id, Handler<Either<String, JsonObject>> handler);
}