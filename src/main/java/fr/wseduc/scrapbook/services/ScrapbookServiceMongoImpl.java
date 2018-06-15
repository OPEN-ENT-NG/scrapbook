package fr.wseduc.scrapbook.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import fr.wseduc.webutils.Server;
import io.vertx.core.AsyncResult;
import io.vertx.core.Vertx;
import io.vertx.core.eventbus.EventBus;
import io.vertx.core.eventbus.Message;
import org.entcore.common.mongodb.MongoDbResult;
import org.entcore.common.service.impl.MongoDbCrudService;
import org.entcore.common.user.UserInfos;
import io.vertx.core.Handler;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

import com.mongodb.DBObject;
import com.mongodb.QueryBuilder;

import fr.wseduc.mongodb.MongoDb;
import fr.wseduc.mongodb.MongoQueryBuilder;
import fr.wseduc.mongodb.MongoUpdateBuilder;
import fr.wseduc.webutils.Either;

/**
 * MongoDB implementation of the scrapbook REST service.
 * Methods are self-explanatory. (CRUD)
 */
public class ScrapbookServiceMongoImpl extends MongoDbCrudService implements ScrapbookService {

	private final String collection;
	private final MongoDb mongo;
	private final EventBus eb;

	public ScrapbookServiceMongoImpl(final String collection, Vertx vertx) {
		super(collection);
		this.collection = collection;
		this.mongo = MongoDb.getInstance();
		this.eb = Server.getEventBus(vertx);
	}

	@Override
	public void createScrapbook(UserInfos user, JsonObject data, Handler<Either<String, JsonObject>> handler) {
		data.put("trashed", 0);
		data.put("name", data.getString("title"));
		if (data.getJsonArray("pages") == null)
			data.put("pages", new JsonArray().add(new JsonObject().put("layers", new JsonArray())));
		super.create(data, user, handler);
	}

	@Override
	public void getScrapbook(String id, Handler<Either<String, JsonObject>> handler) {
		mongo.findOne(collection, MongoQueryBuilder.build(QueryBuilder.start("_id").is(id)), MongoDbResult.validResultHandler(handler));
	}

	@Override
	public void listScrapbooks(UserInfos user, String folder, Handler<Either<String, JsonArray>> handler) {
		QueryBuilder query = new QueryBuilder();

		switch(folder) {
			case "listOwner":
				query = QueryBuilder.start("owner.userId").is(user.getUserId()).and(QueryBuilder.start("trashed").is(0).get());
				break;
			case "listShared":
				List<DBObject> groups = new ArrayList<>();
				groups.add(QueryBuilder.start("userId").is(user.getUserId()).get());
				for (String gpId : user.getGroupsIds()) {
					groups.add(QueryBuilder.start("groupId").is(gpId).get());
				}
				query = QueryBuilder.start("shared").elemMatch(new QueryBuilder().or(groups.toArray(new DBObject[groups.size()])).get());
				break;
			case "listTrashed":
				query = QueryBuilder.start("owner.userId").is(user.getUserId()).and(QueryBuilder.start("trashed").is(1).get());
				break;
		}

		JsonObject projection = new JsonObject();
		projection.put("pages", 0);

		JsonObject sort = new JsonObject().put("modified", -1);

		mongo.find(collection, MongoQueryBuilder.build(query), sort, projection, MongoDbResult.validResultsHandler(handler));
	}

	@Override
	public void updateScrapbook(String id, JsonObject data, Handler<Either<String, JsonObject>> handler) {
		String icon = data.getString("icon");
		data.put("icon", icon == null ? "" : icon);
		if(data.containsKey("title"))
			data.put("name", data.getString("title"));
		super.update(id, data, handler);
	}

	@Override
	public void deleteScrapbook(String id, Handler<Either<String, JsonObject>> handler) {
		super.delete(id, handler);
	}

	@Override
	public void copyScrapbook(UserInfos user, JsonObject data, Handler<Either<String, JsonObject>> handler) {
		createScrapbook(user, data, new Handler<Either<String, JsonObject>>() {
			@Override
			public void handle(Either<String, JsonObject> event) {
				if (event.isRight()) {
					JsonObject j = new JsonObject()
							.put("action", "copyDocument")
							.put("user", new JsonObject().put("userId", user.getUserId()).put("userName", user.getUsername()))
							.put("ownerId", data.getString("ownerId"))
							.put("folder", "media-library")
							.put("protected", true);
					AtomicInteger remainingLayers = new AtomicInteger();
					for (Object page : data.getJsonArray("pages"))
							remainingLayers.addAndGet(((JsonObject) page).getJsonArray("layers").size());
					//Copy of each assets in all layers of all pages
					for (Object page : data.getJsonArray("pages")) {
						for (Object o : ((JsonObject) page).getJsonArray("layers")) {
							JsonObject layer = (JsonObject) o;
							if (layer.getJsonObject("media").getString("src") != null && layer.getJsonObject("media").getString("src").contains("/workspace")) {
								j.put("documentId", layer.getJsonObject("media").getString("src").substring(20));
								eb.send("org.entcore.workspace", j, new Handler<AsyncResult<Message<JsonObject>>>() {
									@Override
									public void handle(AsyncResult<Message<JsonObject>> res) {
										if (res.succeeded()) {
											String newSrc = layer.getJsonObject("media").getString("src").substring(0, 20) + res.result().body().getString("_id");
											layer.getJsonObject("media").put("src", newSrc);
											if (remainingLayers.decrementAndGet() <= 0) {
												updateScrapbook(event.right().getValue().getString("_id"), data, new Handler<Either<String, JsonObject>>() {
													@Override
													public void handle(Either<String, JsonObject> event) {
														handler.handle(event);
													}
												});
											}
										} else
											handler.handle(new Either.Left<>(res.cause().getMessage()));
									}
								});
							} else
								remainingLayers.decrementAndGet();
						}
					}
				}
				else
					handler.handle(event.left());
			}
		});
	}

	@Override
	public void trashScrapbook(String id, Handler<Either<String, JsonObject>> handler) {
		QueryBuilder query = QueryBuilder.start("_id").is(id);
		MongoUpdateBuilder modifier = new MongoUpdateBuilder();
		modifier.set("trashed", 1)
				.set("modified", MongoDb.now())
				.unset("shared");

		mongo.update(collection, MongoQueryBuilder.build(query), modifier.build(), MongoDbResult.validActionResultHandler(handler));
	}

	@Override
	public void recoverScrapbook(String id, Handler<Either<String, JsonObject>> handler) {
		JsonObject data = new JsonObject();
		data.put("trashed", 0);
		super.update(id, data, handler);
	}

	@Override
	public void removeScrapbookFolder(String folderId, Handler<Either<String, JsonObject>> handler){
		QueryBuilder query = QueryBuilder.start("userFolderId").is(folderId);
		MongoUpdateBuilder modifier = new MongoUpdateBuilder();
		modifier.set("trashed", 1)
				.set("modified", MongoDb.now())
				.unset("shared")
				.unset("userFolderId");
		mongo.update(collection, MongoQueryBuilder.build(query), modifier.build(),false, true, MongoDbResult.validActionResultHandler(handler));
	}
}
