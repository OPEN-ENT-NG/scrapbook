package fr.wseduc.scrapbook.explorer;

import fr.wseduc.mongodb.MongoQueryBuilder;
import fr.wseduc.scrapbook.Scrapbook;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.core.logging.Logger;
import io.vertx.core.logging.LoggerFactory;
import io.vertx.ext.mongo.MongoClient;
import io.vertx.ext.mongo.MongoClientDeleteResult;
import org.entcore.common.explorer.ExplorerMessage;
import org.entcore.common.explorer.impl.ExplorerSubResourceMongo;
import org.entcore.common.user.UserInfos;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;

import static com.mongodb.client.model.Filters.in;

public class PagesExplorerPlugin extends ExplorerSubResourceMongo {
    public static final String TYPE = Scrapbook.SCRAPBOOK_TYPE;
    public static final String COLLECTION = Scrapbook.SCRAPBOOK_PAGE_COLLECTION;
    static Logger log = LoggerFactory.getLogger(ScrapbookFolderExplorerPlugin.class);

    public PagesExplorerPlugin(final ScrapbookExplorerPlugin plugin) {
        super(plugin, plugin.getMongoClient());
    }

    @Override
    protected Optional<UserInfos> getCreatorForModel(final JsonObject json) {
        if (!json.containsKey("author") || !json.getJsonObject("author").containsKey("userId")) {
            return Optional.empty();
        }
        final JsonObject author = json.getJsonObject("author");
        final UserInfos user = new UserInfos();
        user.setUserId(author.getString("userId"));
        user.setUsername(author.getString("username"));
        user.setLogin(author.getString("login"));
        return Optional.of(user);
    }

    @Override
    public Future<Void> onDeleteParent(final Collection<String> ids) {
        if (ids.isEmpty()) {
            return Future.succeededFuture();
        }
        final MongoClient mongo = ((ScrapbookExplorerPlugin) super.parent).getMongoClient();
        final JsonObject filter = MongoQueryBuilder.build(in("scrapbook.$id", ids));
        final Promise<MongoClientDeleteResult> promise = Promise.promise();
        log.info("Deleting page related to deleted scrapbook. Number of scrapbooks=" + ids.size());
        mongo.removeDocuments(COLLECTION, filter, promise);
        return promise.future().map(e -> {
            log.info("Deleted page related to deleted scrapbook. Number of pages=" + e.getRemovedCount());
            return null;
        });
    }

    @Override
    public String getEntityType() {
        return Scrapbook.PAGE_TYPE;
    }

    @Override
    protected String getParentId(JsonObject jsonObject) {
        final JsonObject scrapbookRef = jsonObject.getJsonObject("scrapbook");
        return scrapbookRef.getString("$id");
    }


    @Override
    protected Future<ExplorerMessage> doToMessage(final ExplorerMessage message, final JsonObject source) {
        final String id = source.getString("_id");

        JsonArray pageLayers = source.getJsonArray("layers", new JsonArray());
        Boolean hasTextField = pageLayers.stream()
                .filter(JsonObject.class::isInstance)
                .map(JsonObject.class::cast)
                // some layer can have null values and the default JsonObject is not returned...
                .filter(layer -> layer != null && layer.getJsonObject("media", new JsonObject()) != null)
                .anyMatch(layer -> Objects.equals(layer.getJsonObject("media", new JsonObject()).getString("type", ""), "text"));

        StringBuilder pageHtmlContent = new StringBuilder();
        if (hasTextField) {
            pageHtmlContent.append("<div>");
            pageLayers.stream()
                    .filter(JsonObject.class::isInstance)
                    .map(JsonObject.class::cast)
                    // some layer can have null values and the default JsonObject is not returned...
                    .filter(layer -> layer != null && layer.getJsonObject("media", new JsonObject()) != null)
                    .forEach(layer -> {
                        if (Objects.equals(layer.getJsonObject("media", new JsonObject()).getString("type", ""), "text"))
                            pageHtmlContent.append(layer.getJsonObject("media", new JsonObject()).getString("src", ""));
                    });
            pageHtmlContent.append("</div>");
        }

        message.withSubResourceHtml(id, pageHtmlContent.toString(), source.getInteger("version", 0));
        return Future.succeededFuture(message);
    }

    @Override
    protected String getCollectionName() {
        return COLLECTION;
    }

    protected String getParentColumn() {
        return "scrapbook.$id";
    }
}
