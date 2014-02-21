package fr.wseduc.scrapbook;

import edu.one.core.infra.Server;
import fr.wseduc.scrapbook.controllers.ScrapBookController;


public class ScrapBook extends Server {

	@Override
	public void start() {
		super.start();

		ScrapBookController scrapBookController = new ScrapBookController(vertx, container, rm, securedActions);
		scrapBookController.get("", "view");
		scrapBookController.get("/print", "print");
	}

}
