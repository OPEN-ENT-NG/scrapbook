package fr.wseduc.scrapbook.services;

import java.util.ArrayList;
import java.util.List;

import org.entcore.common.mongodb.MongoDbResult;
import org.entcore.common.service.impl.MongoDbCrudService;
import org.entcore.common.user.UserInfos;
import org.vertx.java.core.Handler;
import org.vertx.java.core.json.JsonArray;
import org.vertx.java.core.json.JsonObject;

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

	public ScrapbookServiceMongoImpl(final String collection) {
		super(collection);
		this.collection = collection;
		this.mongo = MongoDb.getInstance();
	}

	@Override
	public void createScrapbook(UserInfos user, JsonObject data, Handler<Either<String, JsonObject>> handler) {
		data.putNumber("trashed", 0);
		data.putArray("pages", new JsonArray().addObject(new JsonObject().putArray("layers", new JsonArray())));
		data.putString("name", data.getString("title"));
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
		projection.putNumber("pages", 0);

		JsonObject sort = new JsonObject().putNumber("modified", -1);

		mongo.find(collection, MongoQueryBuilder.build(query), sort, projection, MongoDbResult.validResultsHandler(handler));
	}

	@Override
	public void updateScrapbook(String id, JsonObject data, Handler<Either<String, JsonObject>> handler) {
		String icon = data.getString("icon");
		data.putString("icon", icon == null ? "" : icon);
		if(data.containsField("title"))
			data.putString("name", data.getString("title"));
		super.update(id, data, handler);
	}

	@Override
	public void deleteScrapbook(String id, Handler<Either<String, JsonObject>> handler) {
		super.delete(id, handler);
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
		data.putNumber("trashed", 0);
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
