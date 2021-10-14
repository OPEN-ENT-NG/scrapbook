import { _, ng, notify, ui, EditTrackingEvent, workspace } from "entcore";
import { scrapbook } from '../model/model';
import { LayersModel, ScrapBookModel, PageModel } from "./commons";
import { MainControllerScope } from "./main";

declare var jQuery;

const workspaceService = workspace.v2.service;

export interface ScrapbookControllerScope extends MainControllerScope {
	display: {
		copyPage?: boolean,
		orderPages?: boolean,
		pickVideo?: boolean,
		resizeThickness?: number
		editedImage: any;
		editImage: boolean;
	}
	media: {
		image?: string
		background?: string,
		music?: string
	}
	scrapbook: ScrapBookModel
	layers: LayersModel
	writeableScrapbooks: any[]
	printed: boolean
	//allPages: PageModel[]
	getPagesForSorting():PageModel[]
	createOrGetNextPage(): void;
	copyPageIn(): void;
	newPage(): void;
	duplicatePage(): void;
	goToIndex(index: number): void;
	removePage(): void;
	previousPage(): void;
	nextPage(): void;
	applyOrder(): void;
	goToIndex(index?: number): void;
	openView(name: string, container: string): void;
	moveToTop(layer: any): void;
	removeLayer(layer: any): void;
	addTextLayer(): void;
	addImageLayer(): void;
	updateImageLayer(): void;
	addBackgroundImage(): void;
	deleteBackgroundImage(): void;
	hasBackgroundImage(): boolean;
	getBackgroundImageUrl(page: any): string;
	getBackgroundColor(page: any): string;
	getCoverColor(): string;
	openVideoDialog(): void;
	addAudioLayer(): void;
	editScrapbook(): void;
	viewScrapbook(): void;
	editCurrentScrapbook(): void;
	removeIcon(): void;
	closeInfos(): Promise<void>;
	saveScrapbook(): Promise<void>;
	saveScrapbookForOrder(): Promise<void>;
	shareScrapbook(): void;
	openPagesReorderDialog(): void;
	openCopyPageDialog(): void;
	refreshImage(layer, current): void;
	clean(layer): void;
	onClose(): void;
	testPages: any;
	dropCallback: any;
	logListEvent: any;
	//
	safeApply:any
	$parent: any;
	$apply: any;
	$destroy: any;
	$watch: any;
	$on: any;
	$refs: any;
}

export let scrapbookController = ng.controller('ScrapbookController', [
	'$scope', '$rootScope', 'route', 'model', ($scope: ScrapbookControllerScope , $rootScope, route, model) => {
		route({
			printScrapbook: function (params) {
				$scope.scrapbook = new scrapbook.Scrapbook({ _id: params.scrapbookId });
				$scope.scrapbook.get();
				$scope.scrapbook.on('pages.change', function () {
					$scope.$apply('pages');
					setTimeout(()=>{
						const imgs = jQuery(document).find("img").toArray();
						for(let img of imgs){
							img.onerror=(()=>{
								img.error = true;
							})
						}
						const isComplete = (img)=>{
							return img.complete || (img.context && img.context.complete)
						}
						$scope.printed = false;
						const it = setInterval(()=>{
							const pending = imgs.filter(img=>!img.error && !isComplete(img));
							if(pending.length == 0){
								clearInterval(it);
								if(!$scope.printed){
									$scope.printed = true;
									window.print()
								}
							}
						},100)
					},500)
				});

			},
			viewScrapbook: function (params) {
				model.on('set-scrapbook', () => {
					$scope.scrapbook = $rootScope.currentFolder.scrapbooks.current;
					$scope.scrapbook.pageIndex = 0;
					$scope.scrapbook.on('change', function () {
						var page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex);
						$scope.layers = page.layers;

						$scope.safeApply('layers');
					});
					if ($scope.scrapbook.pages) {
						$scope.scrapbook.trigger('change');
					}

					$scope.$parent.openView('viewer', 'scrapbook');
				});
			},
			includedView: function () {

			}
		});
		$scope.getPagesForSorting = () => {
			if($scope.scrapbook.pages.all[0].index){
				return $scope.scrapbook.pages.all.slice(0);
			}else{
				return $scope.scrapbook.pages.all.slice(1);
			}
		}
		$scope.openCopyPageDialog = async function(){
			$scope.display.copyPage = true;
			// Init promises
			await Promise.all([
				new Promise((resolve, reject) => {
					model.myScrapbooks.scrapbooks.on('sync', () => {
						resolve(null);
					});
					model.myScrapbooks.sync();
				}),
				new Promise((resolve, reject) => {
					model.sharedScrapbooks.scrapbooks.on('sync', () => {
						resolve(null);
					});
					model.sharedScrapbooks.sync();
				}),
			]);
			// Compute writable scrapbooks
			$scope.writeableScrapbooks = model.myScrapbooks.scrapbooks.all.concat(
				model.sharedScrapbooks.scrapbooks.all.filter(function (scrapbook) {
					return scrapbook.myRights.contrib;
				})
			);
			// Remove the current scrapbook from the list
			for(let i = $scope.writeableScrapbooks.length; i-- > 0;)
				if($scope.writeableScrapbooks[i]._id == $scope.scrapbook._id)
					$scope.writeableScrapbooks.splice(i, 1);
			$scope.safeApply();
		}

		if ($rootScope.currentFolder) {
			$scope.scrapbook = $rootScope.currentFolder.scrapbooks.current;

			$scope.scrapbook.on('change', function () {
				var page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex);
				$scope.layers = page.layers;
				$scope.safeApply('layers');
			});
			if ($scope.scrapbook.pages) {
				$scope.scrapbook.trigger('change');
			}

			$scope.$parent.openView('viewer', 'scrapbook');
		}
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
		$scope.createOrGetNextPage = function () {
			$scope.scrapbook.pageIndex++;
			var page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex) || $scope.scrapbook.newPage();
			$scope.layers = page.layers;
		};

		$scope.copyPageIn = function () {
			notify.info('copy.page.done');
			_.where($scope.writeableScrapbooks, { selected: true }).forEach(function (book) {
				book.get(function () {
					let page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex);
					page = new scrapbook.Page(JSON.parse(JSON.stringify(page)));
					page.index = book.pages.length();
					book.pages.push(page);
					book.save(false, false);
				});
			});

			$scope.display.copyPage = false;
		};

		$scope.newPage = function () {
			$scope.scrapbook.pageIndex++;
			$scope.scrapbook.newPage();
			$scope.layers = $scope.scrapbook.getPage($scope.scrapbook.pageIndex).layers;
		};

		$scope.duplicatePage = function () {
			$scope.scrapbook.duplicatePage($scope.scrapbook.pageIndex);
			$scope.goToIndex($scope.scrapbook.pageIndex + 1);
		};

		$scope.removePage = function (callback?: () => void){
			$scope.openView('confirm-remove', 'lightbox');
			$rootScope.confirm = function () {
				$scope.scrapbook.removePage($scope.scrapbook.pageIndex);
				$scope.previousPage();
				$scope.openView('', 'lightbox');
				callback && callback();
			}
		};

		$scope.previousPage = function () {
			if ($scope.scrapbook.pageIndex > 0) {
				$scope.scrapbook.pageIndex--;
				$scope.layers = $scope.scrapbook.getPage($scope.scrapbook.pageIndex).layers;
			}
		};

		$scope.nextPage = function () {
			if ($scope.scrapbook.pages.length() - 1 > $scope.scrapbook.pageIndex) {
				$scope.scrapbook.pageIndex++;
				$scope.layers = $scope.scrapbook.getPage($scope.scrapbook.pageIndex).layers;
			}
		};

		$scope.applyOrder = function () {
			$scope.display.orderPages = false;
			if ($scope.scrapbook.pages.filter(p => !p.index).length > 1) {
				$scope.scrapbook.pages.forEach((p, i) => {
					if (i) {
						p.index++;
					}
				});
			}

			$scope.goToIndex($scope.scrapbook.pageIndex);
		};

		$scope.goToIndex = function (index) {
			if (index !== undefined) {
				$scope.scrapbook.pageIndex = index;
			}
			if ($scope.scrapbook.pageIndex < 0) {
				$scope.scrapbook.pageIndex = 0;
			}
			if ($scope.scrapbook.pageIndex >= $scope.scrapbook.pages.length()) {
				$scope.scrapbook.pageIndex = $scope.scrapbook.pages.length() - 1;
			}
			$scope.scrapbook.pageIndex = parseInt($scope.scrapbook.pageIndex as any) || 0;
			$scope.layers = $scope.scrapbook.getPage($scope.scrapbook.pageIndex).layers;
		};

		if ($rootScope.pageIndex !== undefined) {
			$scope.scrapbook.pageIndex = $scope.$parent.pageIndex;
			$scope.goToIndex();
		}

		$scope.moveToTop = function (layer) {
			$scope.layers.moveToTop(layer);
		};

		$scope.removeLayer = function (layer) {
			$scope.layers.remove(layer);
		};

		$scope.addTextLayer = function () {
			var layer = new scrapbook.Layer('text');
			$scope.layers.addLayer(layer);
		};

		$scope.media = {};
		$scope.addImageLayer = function () {
			var image = $scope.media.image;
			var layer = new scrapbook.Layer('image');
			layer.media.src = image;
			$scope.layers.addLayer(layer);
		};

		$scope.addBackgroundImage = function () {
			var image = $scope.media.background
			$scope.scrapbook.getPage($scope.scrapbook.pageIndex).background = image
		}

		$scope.deleteBackgroundImage = function () {
			$scope.scrapbook.getPage($scope.scrapbook.pageIndex).background = undefined
		}

		$scope.hasBackgroundImage = function () {
			return !!$scope.scrapbook.getPage($scope.scrapbook.pageIndex).background
		}

		$scope.getBackgroundImageUrl = function (page) {
			if (page instanceof scrapbook.Page) {
				return (page as any).background ? "url(" + (page as any).background + ")" : "none";
			}
			if (typeof page === 'undefined')
				page = $scope.scrapbook.pageIndex;
			return $scope.scrapbook.getPage(page).background ? "url(" + $scope.scrapbook.getPage(page).background + ")" : "none";
		}

		$scope.getBackgroundColor = function (page: any) {
			if (page instanceof scrapbook.Page) {
				return (page as any).backgroundColor ? (page as any).backgroundColor.toString() : ""
			}
			if (typeof page === 'undefined')
				page = $scope.scrapbook.pageIndex;
			return $scope.scrapbook.getPage(page).backgroundColor ? $scope.scrapbook.getPage(page).backgroundColor.toString() : "";
		}

		$scope.getCoverColor = function () {
			return $scope.scrapbook.coverColor ? $scope.scrapbook.coverColor : "";
		}

		$scope.openVideoDialog = function () {
			$scope.display.pickVideo = true;
			$rootScope.confirm = function (videoSource) {
				$scope.display.pickVideo = false;
				var layer = new scrapbook.Layer('video');
				layer.media.src = videoSource;
				computeSizeVideoLayer(layer);
				$scope.layers.addLayer(layer);
			}
		};

		const computeSizeVideoLayer = (layer) => {
			// create tmp element
			let template = document.createElement('template');
			let templateIE;
			if (!template.content) {
				// For IE
				templateIE = document.createElement('div');
				templateIE.setAttribute('type', 'x-template');
				templateIE.innerHTML = layer.media.src;
				template = undefined;
			} else {
				template.innerHTML = layer.media.src;
			}
			const mediaElement = template ? template.content.firstChild as HTMLIFrameElement : templateIE.firstChild as HTMLIFrameElement;
			// get container element
			const container = document.querySelector("section.scrapbook .drawing-zone");
			// compute width & height
			const width = mediaElement.width || mediaElement.style.width;
			const height = mediaElement.height || mediaElement.style.height;
			if (width && height) {
				const widthPercentMatches = width.match(/(\d+)%/);
				const widthPercent = widthPercentMatches && widthPercentMatches[1];
				const widthPx = widthPercent ? parseFloat(widthPercent) / 100 * container.clientWidth : parseFloat(width.match(/(\d+)\w*/)[1]);
				const heightPercentMatches = height.match(/(\d+)%/);
				const heightPercent = heightPercentMatches && heightPercentMatches[1];
				const heightPx = heightPercent ? parseFloat(heightPercent) / 100 * container.clientHeight : parseFloat(height.match(/(\d+)\w*/)[1]);
				layer.w = widthPx;
				layer.h = heightPx;
			}
		};

		$scope.addAudioLayer = function () {
			var music = $scope.media.music;
			var layer = new scrapbook.Layer('audio');
			layer.media.src = music;
			$scope.layers.addLayer(layer);
		};

		$scope.editScrapbook = function () {
			//enable tracking
			$scope.scrapbook.trackingEvent.disabled = false;
			if ($scope.scrapbook.pageIndex === 0) {
				$scope.createOrGetNextPage();
				$scope.scrapbook.guardObjectReset();//dont consider it as change
				$scope.scrapbook.trackingEvent.onCancel();
			}
			$rootScope.pageIndex = $scope.scrapbook.pageIndex;
			$scope.$parent.openView('editor', 'scrapbook');
		};

		$scope.viewScrapbook = function () {
			$scope.scrapbook.trackingEvent.disabled = true;
			$rootScope.pageIndex = $scope.scrapbook.pageIndex;
			$scope.$parent.openView('viewer', 'scrapbook');
		};

		$scope.editCurrentScrapbook = function () {
			const scrapbook = $scope.scrapbook;
			window.location.hash = '/edit-scrapbook/' + scrapbook._id;
		};

		$scope.removeIcon = function () {
			$scope.scrapbook.removeIcon();
		};

		$scope.closeInfos = async function () {
			$scope.scrapbook.guardObjectReset();
			$scope.scrapbook.trackingEvent.onCancel();
			$scope.setFullscreenable(true);
			window.history.back();
			//HACK => angularjs not triggering route action on back
			if((window.location.hash ||"").indexOf("view-scrapbook") > -1){
				$scope.openView('viewer', 'scrapbook');
			}else{	                
				$scope.currentFolder.deselectAll();
				$scope.openView('library/library', 'main');
			}
		};

		$scope.saveScrapbook = function (silent: boolean = false) {
			$scope.scrapbook.trackingEvent.onStop();
			let promise = $scope.scrapbook.save(function() {
				if (!silent) notify.info('scrapbook.saved');
				$scope.scrapbook.trackingEvent.onFinish(true);
			}, function() {
				if (!silent) notify.error('scrapbook.save.error');
				$scope.scrapbook.trackingEvent.onFinish(false);
			});
			return promise;
		};

		$scope.saveScrapbookForOrder = async function () {
			try{
				$scope.scrapbook.trackingEvent.onStop();
				let incIndex:boolean = false;
				$scope.scrapbook.pages.forEach((p, i) => {
					if (i !== 0 && p.index === 0) {
						incIndex = true;
					}
				});

				if (incIndex) {
					$scope.scrapbook.pages.forEach((p, i) => {
						if (i !== 0) {
							p.index++;
						}
					});
				}

				await $scope.scrapbook.save();
				$scope.scrapbook.guardObjectReset();
				$scope.scrapbook.trackingEvent.onFinish(true);
			}catch(e){
				$scope.scrapbook.trackingEvent.onFinish(false);
				throw e;
			}
		};

		$scope.shareScrapbook = function () {
			$rootScope.shared = [$scope.scrapbook];
			$scope.openView('share', 'lightbox');
		};

		$scope.openPagesReorderDialog = function() {
			$scope.display.orderPages = true;
			//$scope.allPages = $scope.getPagesForSorting().sort((a,b) => a.index - b.index);
		}

		$scope.onClose = function() {
			console.log("close");
			$scope.display.editImage = false;
			$scope.display.editedImage = {};
		}

		$scope.refreshImage = function(layer) {
			let timestamp = new Date().getTime();
			layer.media.src = layer.media.src + "?" + timestamp;
			$scope.safeApply();
		}

		const setResizeThickness = () => {
			$scope.display.resizeThickness = ui.breakpoints.checkMaxWidth("tablette") ? 50 : undefined;
			$scope.safeApply();
		};
		setResizeThickness();
		// window.addEventListener('resize', setResizeThickness);

		// #18239 Refresh if a link targets the window itself instead of new tab
		$scope.$on("$locationChangeSuccess", function () {
			$scope.$parent.safeApply();
		});
	}]);