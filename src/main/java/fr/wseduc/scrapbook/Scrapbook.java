package fr.wseduc.scrapbook;

import fr.wseduc.mongodb.MongoDb;
import fr.wseduc.scrapbook.controllers.FolderController;
import fr.wseduc.scrapbook.controllers.ScrapbookController;
import fr.wseduc.scrapbook.explorer.ScrapbookExplorerPlugin;
import fr.wseduc.scrapbook.services.ExportService;
import fr.wseduc.scrapbook.services.ScrapbookMetricsRecorderFactory;
import fr.wseduc.scrapbook.services.impl.ExportServiceImpl;
import fr.wseduc.scrapbook.services.impl.ScrapbookRepositoryEvents;
import fr.wseduc.scrapbook.services.impl.ScrapbookServiceMongoImpl;
import org.entcore.common.explorer.IExplorerPluginClient;
import org.entcore.common.explorer.impl.ExplorerRepositoryEvents;
import org.entcore.common.http.BaseServer;
import org.entcore.common.http.filter.ShareAndOwner;
import org.entcore.common.mongodb.MongoDbConf;
import org.entcore.common.notification.TimelineHelper;
import org.entcore.common.storage.StorageFactory;

import java.util.HashMap;
import java.util.Map;

public class Scrapbook extends BaseServer {


	public final static String APPLICATION = "scrapbook";
	public final static String SCRAPBOOK_TYPE = "scrapbook";
	public final static String SCRAPBOOK_COLLECTION = "scrapbook";
	public final static String SCRAPBOOK_FOLDER_COLLECTION = "scrapbookFolder";
	public final static String SCRAPBOOK_PAGE_COLLECTION = "scrapbookPage";
	ScrapbookExplorerPlugin scrapbookPlugin;

	@Override
	public void start() throws Exception {
		super.start();

		MongoDbConf.getInstance().setCollection("scrapbook");

		ScrapbookMetricsRecorderFactory.init(vertx, config());
		final TimelineHelper notification = new TimelineHelper(vertx, vertx.eventBus(), config);

		ScrapbookRepositoryEvents scrapbookRepositoryEvents = new ScrapbookRepositoryEvents(vertx);

		final IExplorerPluginClient mainClient = IExplorerPluginClient.withBus(vertx, APPLICATION, SCRAPBOOK_TYPE);
		final Map<String, IExplorerPluginClient> pluginClientPerCollection = new HashMap<>();
		pluginClientPerCollection.put(SCRAPBOOK_COLLECTION, mainClient);
		setRepositoryEvents(new ExplorerRepositoryEvents(new ScrapbookRepositoryEvents(vertx), pluginClientPerCollection, mainClient));

		scrapbookPlugin = ScrapbookExplorerPlugin.create(securedActions);

		final ScrapbookServiceMongoImpl scrapbookService = new ScrapbookServiceMongoImpl(this.config(), vertx, getPathPrefix(config()), notification, scrapbookPlugin);
		final ExportService exportService = new ExportServiceImpl(vertx, scrapbookRepositoryEvents);



		addController(new ScrapbookController(SCRAPBOOK_COLLECTION, scrapbookService, exportService, new StorageFactory(vertx, config).getStorage(), vertx));
		addController(new FolderController(SCRAPBOOK_FOLDER_COLLECTION));

		MongoDbConf.getInstance().setCollection(SCRAPBOOK_COLLECTION);
		setDefaultResourceFilter(new ShareAndOwner());

		setRepositoryEvents(scrapbookRepositoryEvents);
		scrapbookPlugin.start();
	}

	@Override
	public void stop() throws Exception {
		super.stop();
		if(scrapbookPlugin != null){
			scrapbookPlugin.stop();
		}
	}

}
