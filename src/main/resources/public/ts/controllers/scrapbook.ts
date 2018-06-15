import { ng, notify, angular, _, $ } from "entcore";
import { scrapbook } from '../model';
import http from 'axios'

export let scrapbookController = ng.controller('ScrapbookController', [
    '$scope', '$rootScope', 'route', 'model', ($scope, $rootScope, route, model) => {
	route({
		printScrapbook: function(params){
		    $scope.scrapbook = new scrapbook.Scrapbook({ _id: params.scrapbookId });
		    $scope.scrapbook.get();
			$scope.scrapbook.on('pages.change', function(){
				$scope.$apply('pages');
				setTimeout(function(){
					if((window as any).noPrint){
						return;
					}
					(window as any).noPrint = true;
					window.print();
				}, 500);
			});

		},
		viewScrapbook: function(params){
			model.on('set-scrapbook', () => {
				$scope.scrapbook = $rootScope.currentFolder.scrapbooks.current;

				$scope.scrapbook.on('change', function(){
					var page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex);
					$scope.layers = page.layers;
					
					$scope.$apply('layers');
				});
				if($scope.scrapbook.pages){
					$scope.scrapbook.trigger('change');
				}

				$scope.$parent.openView('viewer', 'scrapbook');
			});
		},
		includedView: function(){

		}
	});

	$scope.writeableScrapbooks = model.myScrapbooks.scrapbooks.all.concat(
		model.sharedScrapbooks.scrapbooks.filter(function(scrapbook){
			return scrapbook.myRights.contrib;
		})
	);

	if($rootScope.currentFolder){
		$scope.scrapbook = $rootScope.currentFolder.scrapbooks.current;

		$scope.scrapbook.on('change', function(){
			var page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex);
			$scope.layers = page.layers;
			$scope.$apply('layers');
		});
		if($scope.scrapbook.pages){
			$scope.scrapbook.trigger('change');
		}

		$scope.$parent.openView('viewer', 'scrapbook');
	}

	$scope.saveScrapbook = function(){
		notify.info('scrapbook.saved');
		$scope.scrapbook.save();
	};

	$scope.createOrGetNextPage = function(){
		$scope.scrapbook.pageIndex++;
		var page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex) || $scope.scrapbook.newPage();
		$scope.layers = page.layers;
	};

	$scope.copyPageIn = function(){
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

	$scope.newPage = function(){
		$scope.scrapbook.pageIndex++;
		$scope.scrapbook.newPage();
		$scope.layers = $scope.scrapbook.getPage($scope.scrapbook.pageIndex).layers;
	};

	$scope.duplicatePage = function(){
		$scope.scrapbook.duplicatePage($scope.scrapbook.pageIndex);
		$scope.goToIndex($scope.scrapbook.pageIndex + 1);
	};

	$scope.removePage = function(){
		$scope.openView('confirm-remove', 'lightbox');
		$rootScope.confirm = function(){
			$scope.scrapbook.removePage($scope.scrapbook.pageIndex);
			$scope.previousPage();
			$scope.openView('', 'lightbox');
		}
	};

	$scope.previousPage = function(){
		if($scope.scrapbook.pageIndex > 0){
			$scope.scrapbook.pageIndex--;
			$scope.layers = $scope.scrapbook.getPage($scope.scrapbook.pageIndex).layers;
		}
	};

	$scope.nextPage = function(){
		if($scope.scrapbook.pages.length() - 1 > $scope.scrapbook.pageIndex){
			$scope.scrapbook.pageIndex++;
			$scope.layers = $scope.scrapbook.getPage($scope.scrapbook.pageIndex).layers;
		}
	};

	$scope.applyOrder = function(){
		$scope.display.orderPages = false;
		if($scope.scrapbook.pages.filter(p => !p.index).length > 1){
			$scope.scrapbook.pages.forEach((p, i) => {
				if(i){
					p.index++;
				}
			});
		}
		
		$scope.goToIndex($scope.scrapbook.pageIndex);
	};

	$scope.goToIndex = function(index){
		if(index !== undefined){
			$scope.scrapbook.pageIndex = index;
		}
		if($scope.scrapbook.pageIndex < 0){
			$scope.scrapbook.pageIndex = 0;
		}
		if($scope.scrapbook.pageIndex >= $scope.scrapbook.pages.length()){
			$scope.scrapbook.pageIndex = $scope.scrapbook.pages.length() - 1;
		}
		$scope.scrapbook.pageIndex = parseInt($scope.scrapbook.pageIndex) || 0;
		$scope.layers = $scope.scrapbook.getPage($scope.scrapbook.pageIndex).layers;
	};

	if($rootScope.pageIndex !== undefined){
		$scope.scrapbook.pageIndex = $scope.$parent.pageIndex;
		$scope.goToIndex();
	}

	$scope.moveToTop = function(layer){
		$scope.layers.moveToTop(layer);
	};

	$scope.removeLayer = function(layer){
		$scope.layers.remove(layer);
	};

	$scope.addTextLayer = function(){
		var layer = new scrapbook.Layer('text');
		$scope.layers.addLayer(layer);
	};

	$scope.media = {};
	$scope.addImageLayer = function(){
		var image = $scope.media.image;
		var layer = new scrapbook.Layer('image');
		layer.media.src = image;
		$scope.layers.addLayer(layer);
	};

	$scope.addBackgroundImage = function(){
		var image = $scope.media.background
		$scope.scrapbook.getPage($scope.scrapbook.pageIndex).background = image
	}

	$scope.deleteBackgroundImage = function(){
		delete $scope.scrapbook.getPage($scope.scrapbook.pageIndex).background
	}

	$scope.hasBackgroundImage = function(){
		return $scope.scrapbook.getPage($scope.scrapbook.pageIndex).background
	}

	$scope.getBackgroundImageUrl = function(page){
		if(page instanceof scrapbook.Page){
			return page.background ? "url(" + page.background + ")" : "none";
		}
		if(typeof page === 'undefined')
			page = $scope.scrapbook.pageIndex;
		return $scope.scrapbook.getPage(page).background ? "url("+$scope.scrapbook.getPage(page).background+")" : "none";
	}

	$scope.getBackgroundColor = function(page){
		if(page instanceof scrapbook.Page){
			return page.backgroundColor ? page.backgroundColor.toString() : ""
		}
		if(typeof page === 'undefined')
			page = $scope.scrapbook.pageIndex;
		return $scope.scrapbook.getPage(page).backgroundColor ? $scope.scrapbook.getPage(page).backgroundColor.toString() : "";
	}

	$scope.getCoverColor = function(){
		return $scope.scrapbook.coverColor ? $scope.scrapbook.coverColor : "";
	}

	$scope.openVideoDialog = function(){
		$scope.display.pickVideo = true;
		$rootScope.confirm = function(videoSource){
			$scope.display.pickVideo = false;
			var layer = new scrapbook.Layer('video');
			layer.media.src = videoSource;
			$scope.layers.addLayer(layer);
		}
	};

	$scope.addAudioLayer = function(){
		var music = $scope.media.music;
		var layer = new scrapbook.Layer('audio');
		layer.media.src = music;
		$scope.layers.addLayer(layer);
	};

	$scope.editScrapbook = function(){
		if($scope.scrapbook.pageIndex === 0){
			$scope.createOrGetNextPage();
		}
		$rootScope.pageIndex = $scope.scrapbook.pageIndex;
		$scope.$parent.openView('editor', 'scrapbook');
	};

	$scope.viewScrapbook = function(){
		$rootScope.pageIndex = $scope.scrapbook.pageIndex;
		$scope.$parent.openView('viewer', 'scrapbook');
	};

	$scope.editInfos = function(){
		$scope.openView('scrapbook-infos', 'scrapbook');
	};

	$scope.saveInfos = function(){
		if(!$scope.scrapbook.title){
			notify.error('scrapbook.title.missing');
			return;
		}
		$scope.saveScrapbook();
		$scope.scrapbook.one('change', function(){
			$scope.openMyScrapbooks($scope.display.currentUserFolder);
		});
		$scope.openView('viewer', 'scrapbook');
	};

	$scope.removeIcon = function(){
		$scope.scrapbook.removeIcon();
	};

	$scope.closeInfos = function(){
		$scope.openView('viewer', 'scrapbook');
	};

	// #18239 Refresh if a link targets the window itself instead of new tab
	$scope.$on("$locationChangeSuccess", function(){
		$scope.$parent.$apply();
	});
}]);