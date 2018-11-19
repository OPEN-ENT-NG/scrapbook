import { scrapbook } from '../model';
import { ng, notify } from 'entcore';

export let folderController = ng.controller('FolderController', ['$scope', '$rootScope', 'model', ($scope, $rootScope, model) => {
	$scope.userFolder = new scrapbook.UserFolder();
	$scope.create = {
		userFolder: new scrapbook.UserFolder()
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
			$scope.create.userFolder = new scrapbook.UserFolder();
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
		$scope.scrapbook = new scrapbook.Scrapbook();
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
		notify.info("copy.ongoing")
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
	    const newScrapbook = new scrapbook.Scrapbook(JSON.parse($originalEvent.dataTransfer.getData('Text')));
	    newScrapbook.get(function () {
	        newScrapbook.userFolderId = folder._id;
	        newScrapbook.save(function () {
	            model.myScrapbooks.scrapbooks.sync();
	            model.myScrapbooks.one('scrapbooks.sync', function () {
	                $scope.scrapbooks = model.myScrapbooks.scrapbooks.inUserFolder($scope.display.currentUserFolder);
	            });
	        });
	    });
	};

	$scope.dropToTrash = function($originalEvent){
		var newScrapbook = new scrapbook.Scrapbook(JSON.parse($originalEvent.dataTransfer.getData('Text')));
		newScrapbook.trash();
	};

	$scope.share = function(){
		$rootScope.shared = $scope.currentFolder.scrapbooks.selection();
		$scope.openView('share', 'lightbox');
	};

	$scope.openScrapbook = function(scrapbook){
		window.location.hash = '/view-scrapbook/' + scrapbook._id;
	};

	$scope.restore = function(){
		model.trash.restore();
		$scope.scrapbooks = $rootScope.currentFolder.scrapbooks.all;
	};

	$scope.getCoverColor = function(){
		return $scope.scrapbook.coverColor ? $scope.scrapbook.coverColor : "";
	};
}]);