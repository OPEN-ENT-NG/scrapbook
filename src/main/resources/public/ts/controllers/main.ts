import { angular, moment, ng, template, ui } from "entcore";
import { ScrapBook, scrapbook } from "../model";
import { FolderControllerScope, FolderDelegate } from "./folder";
import { http } from "entcore-toolkit";

export interface MainControllerScope extends FolderControllerScope {
	fullscreenable: boolean,
	setFullscreenable: (v: boolean) => void,
	viewsContainers: {
		lightbox?: string
	}
	display: {
		lightbox?: boolean
		copyPage?: boolean,
		orderPages?: boolean,
		pickVideo?: boolean,
		createFolder?: boolean
		moveScrapbooks?: boolean,
		searchText?: string
		scale?: number;
		scaleX?: number;
		scaleY?: number;
		transformStyle?: string;
		transformStyleInverse?: string;
		baseWidth?: number; // Base width of a scrap-book. 900px;
		baseHeight?: number; // Base height of a scrap-book. 630px;
		isEditable?: boolean; // Editable when in landscape orientation with enough width;
		isMobileLandscapeFullscreen?: boolean;
		isMobilePortraitFullscreen?: boolean;
		fullscreen?: boolean;
		isEditingInfos?: boolean;
	}
	viewList(): void;
	openView(name: string, container: string): void;
	containsView(name: string, container: string): void;

	/**
	 * Updates the display scale of the scrapbook. Call it whenever the <div#scrapbook-wrapper> can be resized.
	 */
	computeScale: () => void;
	computeInit: () => void;
	computeLandscapeFullscreen: () => void;
	toggleFullscreen: () => void;
	handleFullscreenKeydown: (e: Event) => void;
}
export const mainController = ng.controller('MainController', ['$scope', '$rootScope', '$window', 'model', 'route', ($scope: MainControllerScope, $rootScope, $window, model, route) => {
	let searchParams = new URLSearchParams(document.location.search);
	$scope.fullscreenable = true;
	$scope.setFullscreenable = function(value: boolean): void {
		$scope.fullscreenable = value;
		$scope.safeApply();
	};
	const isForcedFullscreen = !!searchParams.get('fullscreen');
	$scope.viewsContainers = {};
	$scope.display = {
		scale: 1,
		transformStyle: "none",
		baseWidth: 900,
		baseHeight: 630,
		fullscreen: isForcedFullscreen,
		isMobileLandscapeFullscreen: true,
	};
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
		viewScrapbook: async function (params) {
			// Fix #WB2-1414: show 404 resource error page if resource is in trash
			try {
				await handle404Resource(params.scrapbookId);
			} catch (error) {
                $scope.openView('notfound', 'main');
				return;
			}

			$scope.setFullscreenable(true);
			if ($scope.display.fullscreen) {
				$scope.toggleFullscreen();
			}
			const _scrapbook = new ScrapBook({ _id: params.scrapbookId as string } as any);
            _scrapbook.load(() => {
				$rootScope.currentFolder = model.myScrapbooks;
				$rootScope.currentFolder.scrapbooks.current = new scrapbook.Scrapbook(_scrapbook);
				$rootScope.currentFolder.scrapbooks.current.behaviours('scrapbook');
				model.trigger('set-scrapbook', _scrapbook);
				let scrapbookParentView = isForcedFullscreen ? "scrapbook-fullscreen" : "scrapbook";
				$scope.openView(scrapbookParentView, 'main');
				$scope.safeApply();
            }).catch(e => {
                $scope.openView('notfound', 'main');
            })
		},
		createScrapbook: function (params) {
			$scope.setFullscreenable(true);
			if ($scope.display.fullscreen) {
			  $scope.toggleFullscreen();
			}
			$scope.openView("scrapbook-infos", "main");
			$scope.scrapbook = new scrapbook.Scrapbook();
			$scope.scrapbook.trackingEvent.disabled = true;
			$scope.safeApply();
		},
		editScrapbook: function (params) {
			$scope.setFullscreenable(true);
			if ($scope.display.fullscreen) {
				$scope.toggleFullscreen();
			}
			const _scrapbook = new ScrapBook({ _id: params.scrapbookId as string } as any);
            _scrapbook.sync().then(async () => {
				$rootScope.currentFolder = model.myScrapbooks;
				$rootScope.currentFolder.scrapbooks.current = new scrapbook.Scrapbook(_scrapbook);
				$rootScope.currentFolder.scrapbooks.current.behaviours('scrapbook');
				$scope.openView('scrapbook', 'main');
				$scope.setFullscreenable(false);
				setTimeout(()=>{
					$scope.openView('scrapbook-infos', 'scrapbook');
					$scope.safeApply();
				}, 500)
            }).catch(e => {
                $scope.openView('notfound', 'main');
            })
		},
		includedView: function () {
			$rootScope.currentFolder = model.myScrapbooks;
			$scope.openView('library/library', 'main');
		}
	});

	// Fix #WB2-1414: show 404 resource error page if resource is in trash
    async function handle404Resource(resourceId: string): Promise<"200" | "404"> {
		// To know if the resource has been trashed we need to request Explorer API. The information is not updated in legacy app.
		const explorerResponse = await http.get(
		  `/explorer/resources?application=scrapbook&resource_type=scrapbook&asset_id[]=${resourceId}`
		);
		const explorerResource = explorerResponse?.data?.resources?.find(
		  (resource) => resource.assetId === resourceId
		);
  
		if (
		  explorerResource?.trashed ||
		  explorerResource?.trashedBy?.includes(model.me.userId)
		) {
		  return Promise.reject("404");
		}

		return Promise.resolve("200");
	}

	$scope.openView = function (view, name) {
		if (name === 'lightbox' && view === '') {
			$scope.display.lightbox = false;
			$scope.viewsContainers.lightbox = 'empty';
			return;
		}
		else if (name === 'lightbox') {
			$scope.display.lightbox = true;
		}

		if (view === "scrapbook-infos") {
			$scope.display.isEditingInfos = true;
		} else {
			$scope.display.isEditingInfos = false;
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

	$scope.computeLandscapeFullscreen = () => {
		$scope.display.isEditable = !ui.breakpoints.checkMaxWidth(800);
		const wrapperElement = document.getElementById("scrapbook-wrapper");
		if (!wrapperElement) return;
		const actualWidth = wrapperElement.offsetWidth;
		const actualHeight = (wrapperElement.closest('article') as Element).clientHeight - wrapperElement.offsetTop - ($scope.display.fullscreen && !$scope.display.isEditable ? 4 : 24); // 24px margin-bottom
		$scope.display.isMobileLandscapeFullscreen = !$scope.display.isEditable && (actualWidth / actualHeight - $scope.display.baseWidth / $scope.display.baseHeight) > 0.1;
		$scope.display.isMobilePortraitFullscreen = !$scope.display.isEditable && !$scope.display.isMobileLandscapeFullscreen;
		$scope.display.transformStyle = `translate(${Math.min(0, (actualWidth - $scope.display.baseWidth) / 2)}px, 0) scale(${$scope.display.scale})`;
		$scope.safeApply();
	}

	var w = angular.element($window);
	$scope.computeScale = () => {
		const wrapperElement = document.getElementById("scrapbook-wrapper");
		if (!wrapperElement) return;
		const actualWidth = wrapperElement.offsetWidth;
		const topPosition = wrapperElement.offsetTop;
		const actualHeight = (wrapperElement.closest('article') as Element).clientHeight - wrapperElement.offsetTop - ($scope.display.fullscreen && !$scope.display.isEditable ? 4 : 24); // 24px margin-bottom
		$scope.display.scaleX = actualWidth / $scope.display.baseWidth;
		if ($scope.display.fullscreen) {
			$scope.display.scaleY = actualHeight / $scope.display.baseHeight;
			$scope.display.scale = Math.min($scope.display.scaleX, $scope.display.scaleY);
		} else {
			$scope.display.scale = $scope.display.scaleX;
			$scope.display.scaleY = 1;
		}

		if (!$scope.display.scale) return;

		if (!$scope.display.fullscreen) {
			$scope.display.scale = $scope.display.scale > 1 ? 1 : $scope.display.scale;
		}

		$scope.display.isEditable = !ui.breakpoints.checkMaxWidth(800);
		$scope.display.isMobileLandscapeFullscreen = !$scope.display.isEditable && (actualWidth / actualHeight - $scope.display.baseWidth / $scope.display.baseHeight) > 0.1;
		$scope.display.isMobilePortraitFullscreen = !$scope.display.isEditable && !$scope.display.isMobileLandscapeFullscreen;
		$scope.display.transformStyle = `translate(${Math.min(0, (actualWidth - $scope.display.baseWidth) / 2)}px, ${$scope.display.fullscreen ? (window.innerHeight - topPosition - $scope.display.baseHeight * $scope.display.scale)/2.2 : 0}px) scale(${$scope.display.scale})`;
		$scope.display.transformStyleInverse = `scale(${1 / $scope.display.scale})`;
		$scope.safeApply();
	}

	$scope.computeInit = () => {
		$scope.computeLandscapeFullscreen();
		if (isForcedFullscreen) {
			$scope.toggleFullscreen();
		}
		$scope.computeScale();
		$scope.safeApply();
	}

	w.bind('resize', function () {
		setTimeout(() => {
			$scope.computeLandscapeFullscreen();
			$scope.computeScale();
		}, 100); // Some hack here... Timeout is needed to let iOS Webviews re-render because they handle resize event before new sizes are computed...
	});

	$scope.toggleFullscreen = () => {
		$scope.display.fullscreen = !$scope.display.fullscreen;
		setTimeout(() => $scope.computeScale());
		if (!isForcedFullscreen) {
			if ($scope.display.fullscreen) {
				w.on('keyup', $scope.handleFullscreenKeydown);
				angular.element(document).find('body').addClass('scrapbook-fullscreen');
			} else {
				w.off('keyup', $scope.handleFullscreenKeydown);
				angular.element(document).find('body').removeClass('scrapbook-fullscreen');
			}
		}
	}

	$scope.handleFullscreenKeydown = (e: any) => {
		if (e.key === "Escape") {
			$scope.toggleFullscreen();
		}
	}

	if (isForcedFullscreen) {
		angular.element(document).find('body').addClass('scrapbook-fullscreen');
	} else {
		angular.element(document).find('body').removeClass('scrapbook-fullscreen');
	}

	//start delegate after
	FolderDelegate($scope, $rootScope);
}]);
