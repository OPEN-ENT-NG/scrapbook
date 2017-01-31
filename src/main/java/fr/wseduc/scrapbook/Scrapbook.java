package fr.wseduc.scrapbook;

import fr.wseduc.scrapbook.controllers.ScrapbookController;
import fr.wseduc.scrapbook.controllers.FolderController;
import org.entcore.common.http.BaseServer;
import org.entcore.common.http.filter.ShareAndOwner;
import org.entcore.common.mongodb.MongoDbConf;
import org.entcore.common.service.impl.MongoDbRepositoryEvents;
import org.vertx.java.core.Handler;
import org.vertx.java.core.json.JsonArray;

public class Scrapbook extends BaseServer {

	public final static String SCRAPBOOK_COLLECTION = "scrapbook";
	public final static String SCRAPBOOK_FOLDER_COLLECTION = "scrapbookFolder";

	@Override
	public void start() {
		super.start();
		addController(new ScrapbookController(SCRAPBOOK_COLLECTION));
		addController(new FolderController(SCRAPBOOK_FOLDER_COLLECTION, SCRAPBOOK_COLLECTION));

		MongoDbConf.getInstance().setCollection(SCRAPBOOK_COLLECTION);
		setDefaultResourceFilter(new ShareAndOwner());

		setRepositoryEvents(new MongoDbRepositoryEvents(){
			public void exportResources(String exportId, String userId,
					JsonArray groups, String exportPath, String locale,
					String host, Handler<Boolean> handler) {}
		});
	}

}
