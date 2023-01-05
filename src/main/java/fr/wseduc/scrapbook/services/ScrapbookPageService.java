package fr.wseduc.scrapbook.services;

import fr.wseduc.scrapbook.to.ScrapbookPageView;
import fr.wseduc.webutils.Either;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.entcore.common.user.UserInfos;

/**
 * Generic REST service for scrapbook backend handling.
 */
public interface ScrapbookPageService {

		//CRUD
		Future<ScrapbookPageView> createPage(ScrapbookPageView page, UserInfos user);
		Future<ScrapbookPageView> getPage(final String id, final UserInfos userInfos);
		void updatePage(String id, JsonObject data, Handler<Either<String, JsonObject>> handler);
		void deletePage(String id, Handler<Either<String, JsonObject>> handler);
		void duplicatePage(UserInfos user, JsonObject data, Handler<Either<String, JsonObject>> handler);
		void acquireModificationLock(UserInfos user, JsonObject data, Handler<Either<String, JsonObject>> handler);

}
