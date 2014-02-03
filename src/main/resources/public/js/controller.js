function MainController($scope, model){
	$scope.viewsContainers = {};
	$scope.openView = function(view, name){
		var viewsPath = '/scrapbook/public/template/';
		$scope.viewsContainers[name] = viewsPath + view + '.html';
	};

	$scope.containsView = function(name, view){
		var viewsPath = '/scrapbook/public/template/';
		return $scope.viewsContainers[name] === viewsPath + view + '.html';
	};

	$scope.openView('library', 'main');
}

function FolderController($scope, model){
	$scope.scrapbooks = model.myScrapbooks.scrapbooks;
	$scope.$parent.openView('table-list', 'list');

	model.on('myScrapbooks.scrapbooks.change', function(){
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

	$scope.removeSelection = function(){
		model.myScrapbooks.scrapbooks.toTrash();
	};

	$scope.openScrapbook = function(scrapbook){
		model.myScrapbooks.scrapbooks.current = scrapbook;
		$scope.openView('editor', 'main');
	};
}

function ScrapbookController($scope, model){
	$scope.scrapbook = model.myScrapbooks.scrapbooks.current;
	$scope.layers = $scope.scrapbook.layers;

	model.myScrapbooks.scrapbooks.current.on('change', function(){
		if(!$scope.$$phase){
			$scope.$apply('layers');
		}
	});

	$scope.saveScrapbook = function(){
		$scope.scrapbook.save();
	};

	$scope.moveToTop = function(layer){
		$scope.scrapbook.layers.moveToTop(layer);
	};

	$scope.removeLayer = function(layer){
		$scope.scrapbook.layers.remove(layer);
	};

	$scope.addTextLayer = function(){
		var layer = new Layer('text');
		$scope.scrapbook.layers.push(layer);
		$scope.scrapbook.layers.moveToTop(layer);
	};

	$scope.media = {};
	$scope.addImageLayer = function(){
		var image = $scope.media.images[0];
		var layer = new Layer('image');
		$scope.scrapbook.layers.push(layer);
		$scope.scrapbook.layers.moveToTop(layer);
		layer.uploadImage(image);
	};

	$scope.addAudioLayer = function(){
		var music = $scope.media.musics[0];
		var layer = new Layer('audio');
		$scope.scrapbook.layers.push(layer);
		$scope.scrapbook.layers.moveToTop(layer);
		layer.uploadAudio(music);
	};
}