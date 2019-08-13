import { mainController } from "./controllers/main";
import { scrapbookController } from "./controllers/scrapbook";
import { ng, routes } from "entcore";

import * as directives from './directives';
import { IdAndLibraryResourceInformation, LibraryServiceProvider } from "entcore/types/src/ts/library/library.service";
import { ScrapBook } from "./model";

ng.configs.push(ng.config(['libraryServiceProvider', function (libraryServiceProvider: LibraryServiceProvider<ScrapBook>) {
    libraryServiceProvider.setPublishUrlGetterFromId(function (id: string) {
        return `/scrapbook/${id}/library`;
    });
    libraryServiceProvider.setInvokableResourceInformationGetterFromResource(function () {
        return function (resource: ScrapBook): IdAndLibraryResourceInformation {
            return {id: resource._id, resourceInformation: {cover: resource.icon, title: resource.title}}
        }
    });
}]));

routes.define(function ($routeProvider) {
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

for (let directive in directives) {
    ng.directives.push(directives[directive]);
}
