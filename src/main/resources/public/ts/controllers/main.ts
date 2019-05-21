import { moment, template } from "entcore";
import { ng } from "entcore";
import { FolderDelegate, FolderControllerScope } from "./folder";
import { ScrapbookControllerScope } from "./scrapbook";
import { scrapbook, ScrapBook } from "../model";

interface MainControllerScope extends ScrapbookControllerScope, FolderControllerScope {
	viewsContainers: {
		lightbox?: string
	}
	display: {
		lightbox?: boolean
		copyPage?: boolean,
		orderPages?: boolean,
		pickVideo?: boolean,
		createFolder?: boolean
		moveScrapbooks?: boolean
		searchText?: string
	}
	viewList(): void;
	openView(name: string, container: string): void;
	containsView(name: string, container: string): void;
}
export const mainController = ng.controller('MainController', ['$scope', '$rootScope', 'model', 'route', ($scope: MainControllerScope, $rootScope, model, route) => {
	$scope.viewsContainers = {};
	$scope.display = {};
	$scope.safeApply = function (fn?) {
		const phase = this.$root && this.$root.$$phase;
		if (phase == '$apply' || phase == '$digest') {
			if (fn && (typeof (fn) === 'function')) {
				fn();
			}
		} else {
			this.$apply(fn);
		}
	};
	route({
		viewScrapbook: function (params) {
			const _scrapbook = new ScrapBook({ _id: params.scrapbookId as string } as any);
            _scrapbook.sync().then(async () => {
				$rootScope.currentFolder = model.myScrapbooks;
				$rootScope.currentFolder.scrapbooks.current = new scrapbook.Scrapbook(_scrapbook);
				$rootScope.currentFolder.scrapbooks.current.behaviours()
				model.trigger('set-scrapbook', _scrapbook);
				$scope.openView('scrapbook', 'main');
				$scope.safeApply();
            }).catch(e => {
                $scope.openView('notfound', 'main');
            })
		},
		includedView: function () {
			$rootScope.currentFolder = model.myScrapbooks;
			$scope.openView('library/library', 'main');
		}
	});

	$scope.openView = function (view, name) {
		if (name === 'lightbox' && view === '') {
			$scope.display.lightbox = false;
			$scope.viewsContainers.lightbox = 'empty';
			return;
		}
		else if (name === 'lightbox') {
			$scope.display.lightbox = true;
		}
		template.open(name, view)
	};

	$scope.containsView = function (name, view) {
		return template.contains(name, view)
	};

	$scope.viewList = function () {
		$scope.openView('library/library', 'main');
	};

	$rootScope.longDate = function (dateStr) {
		return moment(dateStr).format('DD MMMM YYYY')
	};
	//start delegate after
	FolderDelegate($scope, $rootScope);
}]);