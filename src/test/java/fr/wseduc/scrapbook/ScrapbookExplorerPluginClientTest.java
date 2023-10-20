package fr.wseduc.scrapbook;

import com.opendigitaleducation.explorer.tests.ExplorerTestHelper;
import fr.wseduc.mongodb.MongoDb;
import fr.wseduc.scrapbook.explorer.PagesExplorerPlugin;
import fr.wseduc.scrapbook.explorer.ScrapbookExplorerPlugin;
import fr.wseduc.scrapbook.services.ScrapbookService;
import fr.wseduc.scrapbook.services.impl.ScrapbookServiceMongoImpl;
import fr.wseduc.webutils.security.SecuredAction;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.mongo.MongoClient;
import io.vertx.ext.unit.Async;
import io.vertx.ext.unit.TestContext;
import io.vertx.ext.unit.junit.VertxUnitRunner;
import org.entcore.common.explorer.IExplorerPluginClient;
import org.entcore.common.explorer.IExplorerPluginCommunication;
import org.entcore.common.mongodb.MongoDbConf;
import org.entcore.common.notification.TimelineHelper;
import org.entcore.common.user.UserInfos;
import org.entcore.test.TestHelper;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.testcontainers.containers.MongoDBContainer;

import java.util.HashMap;
import java.util.Map;

@RunWith(VertxUnitRunner.class)
public class ScrapbookExplorerPluginClientTest {
    @ClassRule
    public static final ExplorerTestHelper explorerTest = new ExplorerTestHelper(ScrapbookExplorerPlugin.APPLICATION);
    private static final TestHelper test = explorerTest.getTestHelper();

    @ClassRule
    public static MongoDBContainer mongoDBContainer = test.database().createMongoContainer();
    static final String application = ScrapbookExplorerPlugin.APPLICATION;
    static final String resourceType = ScrapbookExplorerPlugin.TYPE;
    static ScrapbookService scrapbookService;
    static ScrapbookExplorerPlugin scrapbookPlugin;
    static Map<String, Object> data = new HashMap<>();
    static final UserInfos admin = test.directory().generateUser("admin");
    static final UserInfos user = test.directory().generateUser("user1");
    static final UserInfos user2 = test.directory().generateUser("user2");
    static MongoDb mongo;
    static MongoClient mongoClient;
    static IExplorerPluginClient client;

    @BeforeClass
    public static void setUp(TestContext context) throws Exception {
        user.setLogin("user1");
        user2.setLogin("user2");
        explorerTest.start(context);
        test.database().initMongo(context, mongoDBContainer);
        MongoDbConf.getInstance().setCollection("scrapbook");
        mongo = MongoDb.getInstance();
        final Map<String, SecuredAction> securedActions = test.share().getSecuredActions(context);
        final IExplorerPluginCommunication communication = explorerTest.getCommunication();
        mongoClient = test.database().createMongoClient(mongoDBContainer);
        scrapbookPlugin = new ScrapbookExplorerPlugin(communication, mongoClient, securedActions);
        scrapbookService = new ScrapbookServiceMongoImpl(new JsonObject(), test.vertx(), "/scrapbook",
                new TimelineHelper(test.vertx(), test.vertx().eventBus(), new JsonObject()), scrapbookPlugin, new PagesExplorerPlugin(scrapbookPlugin));
        scrapbookPlugin.start();
        client = IExplorerPluginClient.withBus(test.vertx(), application, resourceType);
        final Async async = context.async();
        explorerTest.initFolderMapping().onComplete(context.asyncAssertSuccess(e -> {
            async.complete();
        }));
    }

    @AfterClass
    public static void tearDown(TestContext context) {
        if(scrapbookPlugin != null) {
            scrapbookPlugin.stop();
        }
    }

    @Test
    public void testCreateScrapbook(final TestContext context) {
        final Async async = context.async();
        createScrapbook(user, "testCreateScrapbook", "subTitle")
        .onSuccess(e -> {
            async.complete();
        })
        .onFailure(context::fail);
    }

    public Future<String> createScrapbook(final UserInfos user, final String title, final String subTitle) {
        final Promise<String> promiseCreateScrapbook = Promise.promise();
        final JsonObject scrapbookData = new JsonObject()
                .put("title", title)
                .put("subTitle", subTitle)
                .put("name", title);
        scrapbookService.createScrapbook(user, scrapbookData, event -> {
            if (event.isLeft()) {
                promiseCreateScrapbook.fail(event.left().getValue());
            } else {
                promiseCreateScrapbook.complete(event.right().getValue().getString("_id"));
            }
        });
        return promiseCreateScrapbook.future();
    }

}
