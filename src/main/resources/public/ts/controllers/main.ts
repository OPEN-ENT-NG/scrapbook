import { moment } from "entcore/libs/moment/moment";
import { ng } from "entcore";

export const mainController = ng.controller('MainController', ['$scope', '$rootScope', 'model', 'route', ($scope, $rootScope, model, route) => {
	$scope.viewsContainers = {};
	$scope.display = {};
	route({
		viewScrapbook: function(params){
			if(model.sharedScrapbooks.scrapbooks.all.length === 0){
				model.sharedScrapbooks.sync();
			}
			else{
				setTimeout(() => model.sharedScrapbooks.trigger('scrapbooks.sync'), 10);
			}
			
			model.sharedScrapbooks.one('scrapbooks.sync', function(){
				var scrapbook = model.sharedScrapbooks.scrapbooks.findWhere({ _id: params.scrapbookId });
				if(!scrapbook){
					$rootScope.currentFolder = model.myScrapbooks;

					if(model.myScrapbooks.scrapbooks.all.length === 0){
						model.myScrapbooks.sync();
					}
					else{
						setTimeout(() => model.myScrapbooks.trigger('scrapbooks.sync'), 10);
					}
					model.myScrapbooks.one('scrapbooks.sync', function(){
						scrapbook = model.myScrapbooks.scrapbooks.findWhere({ _id: params.scrapbookId });
						if(!scrapbook){
							$scope.openView('notfound', 'main');
							return;
						}
						scrapbook.get();
						scrapbook.one('change', function(){
							model.myScrapbooks.scrapbooks.current = scrapbook;
							model.trigger('set-scrapbook', scrapbook);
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
			if(model.me.workflow.scrapbook.create){
				$rootScope.currentFolder = model.myScrapbooks;
			}
			else{
				$rootScope.currentFolder = model.sharedScrapbooks;
			}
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
		return moment(dateStr).format('DD MMMM YYYY')
	};
}]);