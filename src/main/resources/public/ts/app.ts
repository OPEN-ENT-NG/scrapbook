import { mainController } from "./controllers/main";
import { scrapbookController } from "./controllers/scrapbook";
import { ng, routes } from "entcore";

import * as directives from './directives';
import { LibraryServiceProvider } from "entcore/types/src/ts/library/library.service";
import { IdAndLibraryResourceInformation } from "entcore/types/src/ts/library/library.types";
import { ScrapBook } from "./model";

// declare var require: any;
// const dndLists = require('angular-drag-and-drop-lists');

ng.configs.push(ng.config(['libraryServiceProvider', function (libraryServiceProvider: LibraryServiceProvider<ScrapBook>) {
    libraryServiceProvider.setInvokableResourceInformationGetterFromResource(function () {
        return function (resource: ScrapBook): IdAndLibraryResourceInformation {
            return {
                id: resource._id, 
                resourceInformation: {
                    title: resource.title, 
                    cover: resource.icon,
                    application: "ScrapBook",
                    pdfUri: `/scrapbook/print#/print-scrapbook/${resource._id}`
                }
            };
        };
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
        .when('/edit-scrapbook/:scrapbookId', {
            action: 'editScrapbook'
        })
        .otherwise({
            action: 'includedView'
        })
});

//ng.addRequiredModule('dndLists');

ng.controllers.push(mainController, scrapbookController);

for (let directive in directives) {
    ng.directives.push(directives[directive]);
}
