package fr.wseduc.scrapbook;

import fr.wseduc.scrapbook.controllers.ScrapBookController;
import fr.wseduc.webutils.Server;
import fr.wseduc.webutils.request.filter.SecurityHandler;
import org.entcore.common.http.filter.HttpActionFilter;

public class ScrapBook extends Server {

	@Override
	public void start() {
		super.start();

		ScrapBookController scrapBookController = new ScrapBookController(vertx, container, rm, securedActions);
		scrapBookController.get("", "view");
		scrapBookController.get("/print", "print");
		scrapBookController.post("/create", "create");

		SecurityHandler.addFilter(
				new HttpActionFilter(scrapBookController.securedUriBinding(), container.config(), vertx)
		);
	}

}
