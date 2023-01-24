package fr.wseduc.scrapbook;

import fr.wseduc.scrapbook.controllers.FolderController;
import fr.wseduc.scrapbook.controllers.ScrapbookController;
import fr.wseduc.scrapbook.services.ScrapbookMetricsRecorderFactory;
import fr.wseduc.scrapbook.services.impl.ScrapbookRepositoryEvents;
import fr.wseduc.scrapbook.services.impl.ScrapbookServiceMongoImpl;
import org.entcore.common.http.BaseServer;
import org.entcore.common.http.filter.ShareAndOwner;
import org.entcore.common.mongodb.MongoDbConf;
import org.entcore.common.notification.TimelineHelper;

public class Scrapbook extends BaseServer {

	public final static String SCRAPBOOK_COLLECTION = "scrapbook";
	public final static String SCRAPBOOK_FOLDER_COLLECTION = "scrapbookFolder";
	public final static String SCRAPBOOK_PAGE_COLLECTION = "scrapbookPage";

	@Override
	public void start() throws Exception {
		super.start();
		ScrapbookMetricsRecorderFactory.init(vertx, config());
		final TimelineHelper notification = new TimelineHelper(vertx, vertx.eventBus(), config);
		final ScrapbookServiceMongoImpl scrapbookService = new ScrapbookServiceMongoImpl(this.config(), vertx, getPathPrefix(config()), notification);
		addController(new ScrapbookController(SCRAPBOOK_COLLECTION, scrapbookService, vertx));
		addController(new FolderController(SCRAPBOOK_FOLDER_COLLECTION));

		MongoDbConf.getInstance().setCollection(SCRAPBOOK_COLLECTION);
		setDefaultResourceFilter(new ShareAndOwner());

		setRepositoryEvents(new ScrapbookRepositoryEvents(vertx));
	}

}
