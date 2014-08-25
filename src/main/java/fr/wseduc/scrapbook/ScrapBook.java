package fr.wseduc.scrapbook;

import fr.wseduc.scrapbook.controllers.ScrapbookController;
import org.entcore.common.http.BaseServer;
import org.entcore.common.http.filter.ShareAndOwner;
import org.entcore.common.mongodb.MongoDbConf;

public class Scrapbook extends BaseServer {
	
	public final static String SCRAPBOOK_COLLECTION = "scrapbook";

	@Override
	public void start() {
		super.start();
		addController(new ScrapbookController(SCRAPBOOK_COLLECTION));
		MongoDbConf.getInstance().setCollection(SCRAPBOOK_COLLECTION);
		setDefaultResourceFilter(new ShareAndOwner());
	}

}
