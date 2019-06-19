import { ng, ui } from "entcore";
import { LayerModel } from "../controllers/commons";

/**
 * Editor text Layer component that handles an reference to its own LayerModel
 */

export interface EditorImageLayerScope {
    layer: LayerModel;
    removeLayer: (layer: LayerModel) => void;
    moveToTop: (layer: LayerModel) => void;
    display: {
        resizeThickness?: number;
    }
    ratio?: number;
}

function createEventDirective($parse, $rootScope, $exceptionHandler, directiveName, eventName, forceAsync) {
    return {
        restrict: 'A',
        compile: function ($element, attr) {
            // NOTE:
            // We expose the powerful `$event` object on the scope that provides access to the Window,
            // etc. This is OK, because expressions are not sandboxed any more (and the expression
            // sandbox was never meant to be a security feature anyway).
            var fn = $parse(attr[directiveName]);
            return function ngEventHandler(scope, element) {
                element.on(eventName, function (event) {
                    var callback = function () {
                        fn(scope, { $event: event });
                    };

                    if (!$rootScope.$$phase) {
                        scope.$apply(callback);
                    } else if (forceAsync) {
                        scope.$evalAsync(callback);
                    } else {
                        try {
                            callback();
                        } catch (error) {
                            $exceptionHandler(error);
                        }
                    }
                });
            };
        }
    };
}

export const scrapbookEditorImageOnLoadDirective = ng.directive('ngLoad', ['$parse', '$rootScope', '$exceptionHandler', function($parse, $rootScope, $exceptionHandler) {
    return createEventDirective($parse, $rootScope, $exceptionHandler, 'ngLoad', 'load', false);
}])

export const scrapbookEditorImageLayerDirective = ng.directive('scrapbookEditorImageLayer', () => {
    return {
        restrict: 'E',
        scope: {
            layer: '=',
            removeLayer: '=',
            moveToTop: '=',
            display: '='
        },
        controller: ["$scope", function ($scope) {
            $scope.$safeApply = function (fn?) {
                const phase = this.$root && this.$root.$$phase;
                if (phase == '$apply' || phase == '$digest') {
                    if (fn && (typeof (fn) === 'function')) {
                        fn();
                    }
                } else {
                    this.$apply(fn);
                }
            };

            $scope.onload = function (e: Event) {
                // Compute image ratio
                const imageElement: HTMLImageElement = e.target as HTMLImageElement;
                $scope.ratio = imageElement.naturalWidth / imageElement.naturalHeight;

                // Set max width / height if necessary
                if (!$scope.layer.w || !$scope.layer.h) {
                    const container = imageElement.closest('.drawing-zone') as Element;

                    const expectedWidth = Math.max(imageElement.naturalWidth, imageElement.naturalHeight * $scope.ratio);
                    if (expectedWidth + $scope.layer.x > container.clientWidth) {
                        $scope.layer.w = container.clientWidth - $scope.layer.x;
                        $scope.layer.h = $scope.layer.w / $scope.ratio;
                    }
                    const expectedHeight = Math.max(imageElement.naturalHeight, imageElement.naturalWidth / $scope.ratio);
                    if (expectedHeight + $scope.layer.y > container.clientHeight) {
                        $scope.layer.h = container.clientHeight - $scope.layer.y;
                        $scope.layer.w = $scope.layer.h * $scope.ratio;
                    }
                }

                // Apply changes
                $scope.$safeApply();
            }
        }],
        controllerAs: '$ctrl',
        template: `
        <placed-block draggable resizable draggable-prevent-scroll class="media scrapbook-layer-image"
                      resize-thickness="[[display.resizeThickness]]" ratio="[[ratio]]" preserve-ratio
                      x="layer.x" y="layer.y" w="layer.w" h="layer.h" z="layer.z">
            <i class="close" ng-click="removeLayer(layer)"></i>
            <div class="image-container">
                <img draggable="false" ng-src="[[layer.media.src]]" ng-load="onload($event)"/>
            </div>
            <div class="absolute"></div>
            <div class="resize"><i class="resize-full" style="pointer-events: none;"></i></div>
        </placed-block>
        `
    };
});
