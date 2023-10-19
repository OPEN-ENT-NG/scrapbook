package fr.wseduc.scrapbook;

import com.opendigitaleducation.explorer.ingest.IngestJobMetricsRecorderFactory;
import com.opendigitaleducation.explorer.tests.ExplorerTestHelper;
import fr.wseduc.mongodb.MongoDb;
import fr.wseduc.scrapbook.explorer.ScrapbookExplorerPlugin;
import fr.wseduc.scrapbook.explorer.PagesExplorerPlugin;
import fr.wseduc.scrapbook.services.impl.ScrapbookServiceMongoImpl;
import fr.wseduc.webutils.security.SecuredAction;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.mongo.MongoClient;
import io.vertx.ext.unit.TestContext;
import org.entcore.common.explorer.IExplorerPluginCommunication;
import org.entcore.common.explorer.impl.ExplorerSubResource;
import org.entcore.common.mongodb.MongoDbConf;
import org.entcore.common.notification.TimelineHelper;
import org.entcore.common.share.ShareService;
import org.entcore.test.TestHelper;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.Neo4jContainer;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ScrapbookExplorerPluginTest {
    private static final TestHelper test = TestHelper.helper();
    @ClassRule
    public static Neo4jContainer<?> neo4jContainer = test.database().createNeo4jContainer();
    @ClassRule
    public static MongoDBContainer mongoDBContainer = test.database().createMongoContainer().withReuse(true);
    @ClassRule
    public static ExplorerTestHelper explorerTest = new ExplorerTestHelper(ScrapbookExplorerPlugin.APPLICATION);
    static ScrapbookServiceMongoImpl scrapbookService;
    //private final PagesExplorerPlugin scrapbookFoldersExplorerPlugin;
    static ShareService shareService;
    static ScrapbookExplorerPlugin scrapbookPlugin;
    static PagesExplorerPlugin pagesPlugin;

    @BeforeClass
    public static void setUp(TestContext context) throws Exception {
        IngestJobMetricsRecorderFactory.init(test.vertx(), new JsonObject());
        test.database().initNeo4j(context, neo4jContainer);

        explorerTest.start(context);
        test.database().initMongo(context, mongoDBContainer);
        MongoDbConf.getInstance().setCollection("scrapbook");

        final Map<String, SecuredAction> securedActions = test.share().getSecuredActions(context);
        final IExplorerPluginCommunication communication = explorerTest.getCommunication();
        final MongoClient mongoClient = test.database().createMongoClient(mongoDBContainer);
        scrapbookPlugin = new ScrapbookExplorerPlugin(communication, mongoClient, securedActions);
        pagesPlugin = new PagesExplorerPlugin(scrapbookPlugin);
        scrapbookService = new ScrapbookServiceMongoImpl(new JsonObject(), test.vertx(), "",
                new TimelineHelper(test.vertx(), test.vertx().eventBus(), new JsonObject()), scrapbookPlugin, pagesPlugin);
        shareService = scrapbookPlugin.createMongoShareService(Scrapbook.SCRAPBOOK_COLLECTION, securedActions, new HashMap<>());
    }

    static JsonObject createScrapbook(final String name) {
        return new JsonObject().put("title", name).put("description", "description"+name).put("slug", "slug"+name).put("thumbnail", "thumb"+name).put("comment-type", "IMMEDIATE");
    }

}
