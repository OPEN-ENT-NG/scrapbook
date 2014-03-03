package fr.wseduc.scrapbook;

import fr.wseduc.scrapbook.controllers.ActionFilter;
import fr.wseduc.scrapbook.controllers.ScrapBookController;
import fr.wseduc.webutils.Server;
import fr.wseduc.webutils.request.filter.SecurityHandler;
import fr.wseduc.webutils.security.SecuredAction;


public class ScrapBook extends Server {

	@Override
	public void start() {
		super.start();

		ScrapBookController scrapBookController = new ScrapBookController(vertx, container, rm, securedActions);
		scrapBookController.get("", "view");
		scrapBookController.get("/print", "print");

		SecurityHandler.addFilter(
				new ActionFilter(scrapBookController.securedUriBinding(), container.config(), vertx)
		);
	}

}
