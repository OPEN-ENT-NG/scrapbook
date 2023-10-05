package fr.wseduc.scrapbook.explorer;

import fr.wseduc.scrapbook.Scrapbook;
import fr.wseduc.webutils.security.SecuredAction;
import io.vertx.core.Future;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.mongo.MongoClient;
import org.entcore.common.explorer.ExplorerMessage;
import org.entcore.common.explorer.ExplorerPluginFactory;
import org.entcore.common.explorer.IExplorerPlugin;
import org.entcore.common.explorer.IExplorerPluginCommunication;
import org.entcore.common.explorer.impl.ExplorerPluginResourceMongo;
import org.entcore.common.explorer.impl.ExplorerSubResource;
import org.entcore.common.share.ShareService;
import org.entcore.common.user.UserInfos;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class ScrapbookExplorerPlugin extends ExplorerPluginResourceMongo {
    public static final String APPLICATION = Scrapbook.APPLICATION;
    public static final String TYPE = Scrapbook.SCRAPBOOK_TYPE;
    private final MongoClient mongoClient;
    private final Map<String, SecuredAction> securedActions;
    private ShareService shareService;

    public static ScrapbookExplorerPlugin create(Map<String, SecuredAction> securedActions) throws Exception {
        final IExplorerPlugin plugin = ExplorerPluginFactory.createMongoPlugin((params)->{
            return new ScrapbookExplorerPlugin(params.getCommunication(), params.getDb(), securedActions);
        });
        return (ScrapbookExplorerPlugin) plugin;
    }

    public ScrapbookExplorerPlugin(IExplorerPluginCommunication communication, MongoClient mongoClient, final Map<String, SecuredAction> securedActions) {
        super(communication, mongoClient);
        this.mongoClient = mongoClient;
        this.securedActions = securedActions;
    }

    public MongoClient getMongoClient() {return mongoClient;}

    @Override
    protected String getCollectionName() {
        return Scrapbook.SCRAPBOOK_COLLECTION;
    }

    @Override
    protected Map<String, SecuredAction> getSecuredActions() {
        return securedActions;
    }

    public ShareService createShareService(final Map<String, List<String>> groupedActions) {
        this.shareService = createMongoShareService(Scrapbook.SCRAPBOOK_COLLECTION, securedActions, groupedActions);
        return this.shareService;
    }

    @Override
    protected Optional<ShareService> getShareService() {
        return Optional.ofNullable(shareService);
    }

    @Override
    protected String getApplication() {
        return APPLICATION;
    }

    @Override
    protected String getResourceType() {
        return TYPE;
    }

    @Override
    protected Future<ExplorerMessage> doToMessage(ExplorerMessage explorerMessage, JsonObject source) {
        explorerMessage.withName(source.getString("title", ""));
        explorerMessage.withDescription(source.getString("subTitle", ""));

        return Future.succeededFuture(explorerMessage);
    }

    @Override
    protected String getCreatedAtColumn() {
        return "created";
    }

    @Override
    public Optional<UserInfos> getCreatorForModel(final JsonObject json) {
        if(!json.containsKey("owner") || !json.getJsonObject("owner").containsKey("userId")){
            return Optional.empty();
        }
        final JsonObject owner = json.getJsonObject("owner");
        final UserInfos user = new UserInfos();
        user.setUserId( owner.getString("userId"));
        user.setUsername(owner.getString("displayName"));
        user.setLogin(owner.getString("login"));
        return Optional.ofNullable(user);
    }

    @Override
    protected void setCreatorForModel(UserInfos user, JsonObject json) {
        final JsonObject owner = new JsonObject();
        owner.put("userId", user.getUserId());
        owner.put("displayName", user.getUsername());
        owner.put("login", user.getLogin());
        json.put("owner", owner);
    }

    @Override
    protected List<ExplorerSubResource> getSubResourcesPlugin() {
        return new ArrayList<>();
    }
}
