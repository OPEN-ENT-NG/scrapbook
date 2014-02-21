function MainController($scope, model, date){
	$scope.viewsContainers = {};

	$scope.openView = function(view, name){
		if(name === 'lightbox' && view === ''){
			ui.hideLightbox()
		}
		else if(name === 'lightbox'){
			ui.showLightbox();
		}
		var viewsPath = '/scrapbook/public/template/';
		$scope.viewsContainers[name] = viewsPath + view + '.html';
	};

	$scope.containsView = function(name, view){
		var viewsPath = '/scrapbook/public/template/';
		return $scope.viewsContainers[name] === viewsPath + view + '.html';
	};

	$scope.openView('library', 'main');

	$scope.viewList = function(){
		model.myScrapbooks.scrapbooks.sync();
		$scope.openView('library', 'main');
	};

	$scope.longDate = function(dateStr){
		return moment(dateStr.split(' ')[0]).format('DD MMMM YYYY');
	};
}

function FolderController($scope, $rootScope, model){
	$scope.scrapbooks = model.myScrapbooks.scrapbooks;
	$rootScope.currentFolder = model.myScrapbooks;

	$scope.$parent.openView('table-list', 'list');

	$scope.select = { all: false };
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
		$scope.$parent.openView('new-scrapbook', 'list');
		$scope.scrapbooks.current = new Scrapbook();
	};

	$scope.createScrapbook = function(){
		$scope.scrapbooks.current.create();
		$scope.$parent.openView('table-list', 'list');
	};

	$scope.setIcon = function(){
		$scope.scrapbooks.current.setIcon();
	};

	$scope.openMyScrapbooks = function(){
		$rootScope.currentFolder = model.myScrapbooks;
		model.myScrapbooks.sync();
		$scope.scrapbooks = model.myScrapbooks.scrapbooks;
		$scope.$parent.openView('table-list', 'list');
	};

	$scope.openTrash = function(){
		$rootScope.currentFolder = model.trash;
		model.trash.sync();
		$scope.scrapbooks = model.trash.scrapbooks;
		$scope.$parent.openView('table-list', 'list');
	};

	$scope.openSharedScrapbooks = function(){
		$rootScope.currentFolder = model.sharedScrapbooks;
		model.sharedScrapbooks.sync();
		$scope.scrapbooks = model.sharedScrapbooks.scrapbooks;
		$scope.$parent.openView('table-list', 'list');
	};

	$scope.removeSelection = function(){
		$rootScope.currentFolder.scrapbooks.remove();
	};

	$scope.share = function(){
		$rootScope.shared = $scope.currentFolder.scrapbooks.selection();
		$scope.openView('share', 'lightbox');
	};

	$scope.openScrapbook = function(scrapbook){
		$rootScope.currentFolder.scrapbooks.current = scrapbook;
		$scope.openView('viewer', 'main');
	};

	$scope.restore = function(){
		model.trash.restore();
	};
}

function ScrapbookController($scope, $rootScope, model){
	$scope.scrapbook = $rootScope.currentFolder.scrapbooks.current;
	$scope.display = {
		pageIndex: 0
	};

	$scope.saveScrapbook = function(){
		$scope.scrapbook.save();
	};

	$scope.createOrGetNextPage = function(){
		$scope.display.pageIndex++;
		var page = $scope.scrapbook.getPage($scope.display.pageIndex) || $scope.scrapbook.newPage();
		$scope.layers = page.layers;
	};

	$scope.newPage = function(){
		$scope.scrapbook.newPage();
		$scope.goToIndex($scope.scrapbook.pages.length() - 1);
	};

	$scope.removePage = function(){
		$scope.scrapbook.removePage($scope.display.pageIndex);
		$scope.previousPage();
	};

	$scope.previousPage = function(){
		if($scope.display.pageIndex > 0){
			$scope.display.pageIndex--;
			$scope.layers = $scope.scrapbook.getPage($scope.display.pageIndex).layers;
		}
	};

	$scope.nextPage = function(){
		if($scope.scrapbook.pages.length() - 1 > $scope.display.pageIndex){
			$scope.display.pageIndex++;
			$scope.layers = $scope.scrapbook.getPage($scope.display.pageIndex).layers;
		}
	};

	$scope.goToIndex = function(index){
		if(index !== undefined){
			$scope.display.pageIndex = index;
		}
		if($scope.display.pageIndex < 0){
			$scope.display.pageIndex = 0;
		}
		if($scope.display.pageIndex >= $scope.scrapbook.pages.length()){
			$scope.display.pageIndex = $scope.scrapbook.pages.length() - 1;
		}
		$scope.layers = $scope.scrapbook.getPage($scope.display.pageIndex).layers;
	};

	if($rootScope.pageIndex !== undefined){
		$scope.display.pageIndex = $scope.$parent.pageIndex;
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
		$scope.layers.push(layer);
		$scope.layers.moveToTop(layer);
	};

	$scope.media = {};
	$scope.addImageLayer = function(){
		var image = $scope.media.images[0];
		var layer = new Layer('image');
		$scope.layers.push(layer);
		$scope.layers.moveToTop(layer);
		layer.uploadImage(image);

		layer.on('change', function(){
			if(!$scope.$$phase){
				$scope.$apply('layers');
			}
		});
	};

	$scope.addAudioLayer = function(){
		var music = $scope.media.musics[0];
		var layer = new Layer('audio');
		$scope.layers.push(layer);
		$scope.layers.moveToTop(layer);
		layer.uploadAudio(music);

		layer.on('change', function(){
			if(!$scope.$$phase){
				$scope.$apply('layers');
			}
		});
	};

	$scope.editScrapbook = function(){
		$rootScope.pageIndex = $scope.display.pageIndex;
		$scope.$parent.openView('editor', 'main');
	};

	$scope.viewScrapbook = function(){
		$rootScope.pageIndex = $scope.display.pageIndex;
		$scope.$parent.openView('viewer', 'main');
	};
}