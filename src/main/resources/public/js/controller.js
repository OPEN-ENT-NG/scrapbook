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

function MainController($scope, $rootScope, model, date, route){
	$scope.viewsContainers = {};
	$scope.display = {};
	route({
		viewScrapbook: function(params){
			model.sharedScrapbooks.sync();
			model.sharedScrapbooks.one('scrapbooks.sync', function(){
				var scrapbook = model.sharedScrapbooks.scrapbooks.findWhere({ _id: params.scrapbookId });
				if(!scrapbook){
					model.myScrapbooks.sync();
					$rootScope.currentFolder = model.myScrapbooks;
					model.myScrapbooks.one('scrapbooks.sync', function(){
						scrapbook = model.myScrapbooks.scrapbooks.findWhere({ _id: params.scrapbookId });
						if(!scrapbook){
							$scope.openView('notfound', 'main');
							return;
						}
						scrapbook.get();
						scrapbook.on('change', function(){
							model.myScrapbooks.scrapbooks.current = scrapbook;
							$scope.openView('scrapbook', 'main');
							$scope.$apply('scrapbook');
						});
					});
				}
				else{
				    scrapbook.get();
					scrapbook.on('change', function(){
						$rootScope.currentFolder = model.sharedScrapbooks;
						model.sharedScrapbooks.scrapbooks.current = scrapbook;
						$scope.openView('scrapbook', 'main');
						$scope.$apply('scrapbook');
					});
				}
			});
		},
		includedView: function(){
			$scope.openView('library', 'main');
		}
	});

	$scope.openView = function(view, name){
		if(name === 'lightbox' && view === ''){
			$scope.display.lightbox = false;
			$scope.viewsContainers.lightbox = 'empty';
			return;
		}
		else if(name === 'lightbox'){
			$scope.display.lightbox = true;
		}
		var viewsPath = '/scrapbook/public/template/';
		$scope.viewsContainers[name] = viewsPath + view + '.html';
	};

	$scope.containsView = function(name, view){
		var viewsPath = '/scrapbook/public/template/';
		return $scope.viewsContainers[name] === viewsPath + view + '.html';
	};

	$scope.viewList = function(){
		$scope.openView('library', 'main');
	};

	$rootScope.longDate = function(dateStr){
		return date.create(dateStr).format('DD MMMM YYYY')
	};
}

function FolderController($scope, $rootScope, model, notify){
	$scope.userFolder = new UserFolder();
	$scope.create = {
		userFolder: new UserFolder()
	};
	$scope.myScrapbooks = model.myScrapbooks;

	if(model.me.workflow.scrapbook.create){
		$scope.scrapbooks = model.myScrapbooks.scrapbooks.inUserFolder();
		$rootScope.currentFolder = model.myScrapbooks;
		if(!model.myScrapbooks.scrapbooks.length()){
			model.myScrapbooks.sync();
			model.myScrapbooks.userFolders.sync();
			model.myScrapbooks.scrapbooks.one('sync', function(){
				$scope.scrapbooks = model.myScrapbooks.scrapbooks.inUserFolder($scope.display.currentUserFolder);
			});
		}
	}
	else{
		$scope.scrapbooks = model.sharedScrapbooks.scrapbooks.all;
		$rootScope.currentFolder = model.sharedScrapbooks;
	}

	if(!model.sharedScrapbooks.scrapbooks.length()){
		model.sharedScrapbooks.sync();
	}

	$rootScope.$on('share-updated', function(){
		model.myScrapbooks.sync();
		model.myScrapbooks.scrapbooks.one('sync', function(){
			$scope.scrapbooks = model.myScrapbooks.scrapbooks.inUserFolder($scope.display.currentUserFolder);
		});
	});

	$scope.scrapbook = {};

	$scope.$parent.openView('icons-list', 'list');

	$scope.select = { all: false };

	$scope.createUserFolder = function(){
		$scope.display.createFolder = false;
		$scope.create.userFolder.save();
		model.myScrapbooks.userFolders.push($scope.create.userFolder);
		model.myScrapbooks.userFolders.last().one('change', function(){
			$scope.openMyScrapbooks(model.myScrapbooks.userFolders.last());
			$scope.create.userFolder = new UserFolder();
		});
	};

	$scope.switchAll = function(){
		if($scope.select.all){
			$rootScope.currentFolder.scrapbooks.selectAll();
		}
		else{
			$rootScope.currentFolder.scrapbooks.deselectAll();
		}
	};

	model.on('myScrapbooks.scrapbooks.change, trash.scrapbooks.change, sharedScrapbooks.scrapbooks.change', function(){
		$scope.$apply('scrapbooks');
	});

	$scope.newScrapbook = function(){
		$scope.$parent.openView('scrapbook-infos', 'list');
		$scope.scrapbook = new Scrapbook();
		if($scope.display.currentUserFolder){
			$scope.scrapbook.userFolderId = $scope.display.currentUserFolder._id;
		}
		$scope.scrapbook.on('change', function(){
			$scope.$apply('scrapbook');
		})
	};

	$scope.editInfos = function () {
		$scope.$parent.openView('scrapbook-infos', 'list');
		$scope.scrapbook = $rootScope.currentFolder.scrapbooks.selection()[0];
		$scope.scrapbook.get();
		$scope.scrapbook.on('change', function(){
			$scope.$apply('scrapbook');
		});
	};

	$scope.saveInfos = function(){
		if(!$scope.scrapbook.title){
			notify.error('scrapbook.title.missing');
			return;
		}
		if($scope.scrapbook._id){
			$scope.scrapbook.save();
		}
		else{
			$scope.scrapbook.create(function(){
				$scope.scrapbooks = model.myScrapbooks.scrapbooks.inUserFolder($scope.display.currentUserFolder);
			});
		}
		notify.info('scrapbook.saved');
		$scope.$parent.openView('icons-list', 'list');
	};

	$scope.closeInfos = function(){
		$scope.openView('icons-list', 'list')
	};

	$scope.setIcon = function(){
		$scope.scrapbook.setIcon();
	};

	$scope.removeIcon = function(){
		$scope.scrapbook.removeIcon();
	};

	$scope.openMyScrapbooks = function(userFolder){
		$rootScope.currentFolder = model.myScrapbooks;
		$scope.display.currentUserFolder = userFolder;
		$scope.scrapbooks = model.myScrapbooks.scrapbooks.inUserFolder(userFolder);
		$scope.$parent.openView('icons-list', 'list');
	};

	$scope.openTrash = function(){
		$rootScope.currentFolder = model.trash;
		model.trash.sync();
		model.trash.one('scrapbooks.sync', function(){
			$scope.scrapbooks = model.trash.scrapbooks.all;
			$scope.$parent.openView('icons-list', 'list');
		})
	};

	$scope.openSharedScrapbooks = function(){
		$rootScope.currentFolder = model.sharedScrapbooks;
		model.sharedScrapbooks.sync();
		$scope.scrapbooks = model.sharedScrapbooks.scrapbooks.all;
		$scope.$parent.openView('icons-list', 'list');
	};

	$scope.removeSelection = function(){
		$rootScope.currentFolder.scrapbooks.remove();
		if($rootScope.currentFolder.name === 'myScrapbooks'){
			$scope.openMyScrapbooks($scope.display.currentUserFolder);
		}
		else{
			$scope.scrapbooks = $rootScope.currentFolder.scrapbooks.all;
		}
	};

	$scope.copyInMyScrapbooks = function(){
		notify.info('copy.done');
		$rootScope.currentFolder.copyInMyScrapbooks(function(){
			$scope.openMyScrapbooks($scope.display.currentUserFolder);
		});
	};

	$scope.moveScrapbooks = function(destination){
        var selection = $scope.myScrapbooks.scrapbooks.selection()
        var countdown = selection.length
        var finalAction = function(){
            if(--countdown <= 0){
                $scope.scrapbooks = model.myScrapbooks.scrapbooks.inUserFolder($scope.display.currentUserFolder);
        		$scope.display.moveScrapbooks = false;
                $scope.$apply();
            }
        }
		$scope.myScrapbooks.scrapbooks.selection().forEach(function(scrapbook){
            scrapbook.get(function () {
    	        scrapbook.userFolderId = destination._id;
                scrapbook.save(finalAction)
    	    });
		});
	};

	$scope.drag = function(item, $originalEvent){
		$originalEvent.dataTransfer.setData('Text', JSON.stringify(item));
	};

	$scope.dropTo = function(folder, $originalEvent){
	    var scrapbook = new Scrapbook(JSON.parse($originalEvent.dataTransfer.getData('Text')));
	    scrapbook.get(function () {
	        scrapbook.userFolderId = folder._id;
	        scrapbook.save(function () {
	            model.myScrapbooks.scrapbooks.sync();
	            model.myScrapbooks.one('scrapbooks.sync', function () {
	                $scope.scrapbooks = model.myScrapbooks.scrapbooks.inUserFolder($scope.display.currentUserFolder);
	            });
	        });
	    });
	};

	$scope.dropToTrash = function($originalEvent){
		var scrapbook = new Scrapbook(JSON.parse($originalEvent.dataTransfer.getData('Text')));
		scrapbook.trash();
	};

	$scope.share = function(){
		$rootScope.shared = $scope.currentFolder.scrapbooks.selection();
		$scope.openView('share', 'lightbox');
	};

	$scope.openScrapbook = function(scrapbook){
		$rootScope.currentFolder.scrapbooks.current = scrapbook;
        scrapbook.get(function(){
            $scope.openView('scrapbook', 'main');
        })
	};

	$scope.restore = function(){
		model.trash.restore();
		$scope.scrapbooks = $rootScope.currentFolder.scrapbooks.all;
	};

	$scope.getCoverColor = function(){
		return $scope.scrapbook.coverColor ? $scope.scrapbook.coverColor : "";
	};
}

function ScrapbookController($scope, $rootScope, route, model){
	route({
		printScrapbook: function(params){
		    $scope.scrapbook = new Scrapbook({ _id: params.scrapbookId });
		    $scope.scrapbook.get();
			$scope.scrapbook.on('pages.change', function(){
				$scope.$apply('pages');
				setTimeout(function(){
					if(window.noPrint){
						return;
					}
					window.noPrint = true;
					window.print();
				}, 500);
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
		_.where($scope.writeableScrapbooks, { selected: true }).forEach(function (scrapbook) {
		    scrapbook.get(function () {
		        scrapbook.pages.push($scope.scrapbook.getPage($scope.scrapbook.pageIndex));
		        scrapbook.save(false, false);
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
		$scope.scrapbook.pages.rest(1).forEach(function(page){
			page.index ++;
		});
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
		var layer = new Layer('text');
		$scope.layers.addLayer(layer);
	};

	$scope.media = {};
	$scope.addImageLayer = function(){
		var image = $scope.media.image;
		var layer = new Layer('image');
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
		if(page instanceof Page){
			return page.background ? "url(" + page.background + ")" : "none";
		}
		if(typeof page === 'undefined')
			page = $scope.scrapbook.pageIndex;
		return $scope.scrapbook.getPage(page).background ? "url("+$scope.scrapbook.getPage(page).background+")" : "none";
	}

	$scope.getBackgroundColor = function(page){
		if(page instanceof Page){
			return page.backgroundColor ? page.backgroundColor.toString() : ""
		}
		if(typeof page_nb === 'undefined')
			page = $scope.scrapbook.pageIndex;
		return $scope.scrapbook.getPage(page).backgroundColor ? $scope.scrapbook.getPage(page).backgroundColor.toString() : "";
	}

	$scope.getCoverColor = function(){
		return $scope.scrapbook.coverColor ? $scope.scrapbook.coverColor : "";
	}

	$scope.openVideoDialog = function(){
		$scope.openView('video-layer', 'lightbox');
		$rootScope.confirm = function(videoSource){
			$scope.openView('', 'lightbox');
			var layer = new Layer('video');
			videoSource = videoSource.replace('http://', 'https://');
			if(videoSource.indexOf('youtube') !== -1){
				var sourceSplit = videoSource.split('" frame');
				sourceSplit[0] += '?wmode=transparent';
				videoSource = sourceSplit.join('" frame');
			}
			layer.media.src = videoSource;
			$scope.layers.addLayer(layer);
		}
	};

	$scope.addAudioLayer = function(){
		var music = $scope.media.music;
		var layer = new Layer('audio');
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
}
