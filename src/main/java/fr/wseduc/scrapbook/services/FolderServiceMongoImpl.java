package fr.wseduc.scrapbook.services;

import fr.wseduc.webutils.Either;
import org.entcore.common.service.impl.MongoDbCrudService;
import org.vertx.java.core.Handler;
import org.vertx.java.core.json.JsonObject;

public class FolderServiceMongoImpl extends MongoDbCrudService implements FolderService{

    public FolderServiceMongoImpl(String collection) {
        super(collection);
    }

    @Override
    public void deleteFolder(String id, Handler<Either<String, JsonObject>> handler) {
        super.delete(id, handler);
    }
}
