package fr.wseduc.scrapbook.services;

import org.entcore.common.user.UserInfos;
import io.vertx.core.Handler;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

import fr.wseduc.webutils.Either;

/**
 * Generic REST service for scrapbook backend handling.
 */
public interface ScrapbookService {

		//CRUD
		public void createScrapbook(UserInfos user, JsonObject data, Handler<Either<String, JsonObject>> handler);
		public void getScrapbook(String id, Handler<Either<String, JsonObject>> handler);
		public void listScrapbooks(UserInfos user, String filter, Handler<Either<String, JsonArray>> handler);
		public void updateScrapbook(String id, JsonObject data, Handler<Either<String, JsonObject>> handler);
		public void deleteScrapbook(String id, Handler<Either<String, JsonObject>> handler);
		public void copyScrapbook(UserInfos user, JsonObject data, Handler<Either<String, JsonObject>> handler);
		
		//TRASHBIN
		public void trashScrapbook(String id, Handler<Either<String, JsonObject>> handler);
		public void recoverScrapbook(String id, Handler<Either<String, JsonObject>> handler);
		public void removeScrapbookFolder(String folderId, Handler<Either<String, JsonObject>> handler);

}
