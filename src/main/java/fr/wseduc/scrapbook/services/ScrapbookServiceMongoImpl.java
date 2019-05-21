package fr.wseduc.scrapbook.services;

import java.util.*;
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
			case "all": {
				//owner
				final QueryBuilder owner = QueryBuilder.start("owner.userId").is(user.getUserId());
				//shared
				final List<DBObject> groups = new ArrayList<>();
				groups.add(QueryBuilder.start("userId").is(user.getUserId()).get());
				for (String gpId : user.getGroupsIds()) {
					groups.add(QueryBuilder.start("groupId").is(gpId).get());
				}
				final QueryBuilder sharedQuery = QueryBuilder.start("shared").elemMatch(new QueryBuilder().or(groups.toArray(new DBObject[groups.size()])).get());
				query = new QueryBuilder().or(owner.get(), sharedQuery.get());
				break;
			}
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
			case "listOwner":
			default:
				query = QueryBuilder.start("owner.userId").is(user.getUserId()).and(QueryBuilder.start("trashed").is(0).get());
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
					Set<String> distinctIds = new HashSet<>();
					JsonObject j = new JsonObject()
							.put("action", "copyDocument")
							.put("user", new JsonObject().put("userId", user.getUserId()).put("userName", user.getUsername()))
							.put("ownerId", data.getString("ownerId"))
							.put("folder", "media-library")
							.put("protected", true);

					//Getting distinct ids
					if (data.getString("icon") != null && data.getString("icon").length() > 20)
						distinctIds.add(data.getString("icon").substring(20));
					for (Object p : data.getJsonArray("pages")){
						JsonObject page = ((JsonObject) p);
						if (page.getString("background") != null){
							distinctIds.add(page.getString("background").substring(20));
						}
						for (Object l : page.getJsonArray("layers")) {
							JsonObject layer = ((JsonObject) l);
							if (layer.getJsonObject("media").getString("src") != null && layer.getJsonObject("media").getString("src").contains("/workspace")) {
								distinctIds.add(layer.getJsonObject("media").getString("src").substring(20));
							}
						}
					}

					AtomicInteger remainingLayers = new AtomicInteger(distinctIds.size());
					HashMap<String, String> idsCorrel = new HashMap<>();
					distinctIds.forEach(resourceId -> {
						eb.send("org.entcore.workspace", j.copy().put("documentId", resourceId), (Handler<AsyncResult<Message<JsonObject>>>) res -> {
							if (res.succeeded()) {
								idsCorrel.put(resourceId, res.result().body().getString("_id"));
								if (remainingLayers.decrementAndGet() == 0) {

									//Replacement
									if (data.getString("icon") != null && data.getString("icon").length()>20)
										data.put("icon", "/workspace/document/" + idsCorrel.get(data.getString("icon").substring((20))));
									for (Object p : data.getJsonArray("pages")){
										JsonObject page = ((JsonObject) p);
										if (page.getString("background") != null){
											page.put("background", "/workspace/document/" + idsCorrel.get(page.getString("background").substring((20))));
										}
										for (Object l : page.getJsonArray("layers")) {
											JsonObject layer = ((JsonObject) l);
											if (layer.getJsonObject("media").getString("src") != null && layer.getJsonObject("media").getString("src").contains("/workspace")) {
												layer.getJsonObject("media").put("src", "/workspace/document/" + idsCorrel.get(layer.getJsonObject("media").getString("src").substring(20)));
											}
										}
									}

									updateScrapbook(event.right().getValue().getString("_id"), data, new Handler<Either<String, JsonObject>>() {
										@Override
										public void handle(Either<String, JsonObject> event1) {
											if (event.isRight())
												handler.handle(event1.right());
											else
												handler.handle(event1.left());
										}
									});
								}
							} else
								handler.handle(new Either.Left<>(res.cause().getMessage()));
						});
					});
					handler.handle(event.right());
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
