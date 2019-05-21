import { mainController } from "./controllers/main";
import { scrapbookController } from "./controllers/scrapbook";
import { ng, routes } from "entcore";

routes.define(function($routeProvider){
	$routeProvider
		.when('/print-scrapbook/:scrapbookId', {
			action: 'printScrapbook'
		})
		.when('/view-scrapbook/:scrapbookId', {
			action: 'viewScrapbook'
		})
		.otherwise({
			action: 'includedView'
		})
});

ng.controllers.push(mainController, scrapbookController);