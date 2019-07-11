import { ng, ui } from "entcore";
import { LayerModel } from "../controllers/commons";

/**
 * Editor video Layer component that handles an reference to its own LayerModel
 */

export interface EditorVideoLayerScope {
    layer: LayerModel;
    removeLayer: (layer: LayerModel) => void;
    moveToTop: (layer: LayerModel) => void;
    display: {
        resizeThickness?: number;
    }
}

export const scrapbookEditorVideoLayerCompileDirective = ng.directive('compile', ['$compile', function ($compile) {
    return function(scope, element, attrs) {
        scope.$watch(
            function(scope) {
                // watch the 'compile' expression for changes
                return scope.$eval(attrs.compile);
            },
            function(value) {
                // when the 'compile' expression changes
                // assign it into the current DOM
                element.html(value);

                // compile the new DOM and link it to the current
                // scope.
                // NOTE: we only compile .childNodes so that
                // we don't get into infinite loop compiling ourselves
                $compile(element.contents())(scope);
            }
        );
    };
}])

export const scrapbookEditorVideoLayerDirective = ng.directive('scrapbookEditorVideoLayer', () => {
    return {
        restrict: 'E',
        scope: {
            layer: '=',
            removeLayer: '=',
            moveToTop: '=',
            display: '='
        },
        controller: ["$scope", function($scope) {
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

            $scope.$on('resizing', function(event, data) {
                $scope.onResize(data);
            });

            $scope.onResize = (data: {w: string, h: string, target: HTMLElement}) => {
                const iframeElement = (data.target as Element).querySelector('iframe');
                if (iframeElement) {
                    iframeElement.setAttribute('width', data.w);
                    iframeElement.setAttribute('height', data.h);
                    iframeElement.style.width = "";
                    iframeElement.style.height = "";
                    $scope.layer.media.src = iframeElement.outerHTML;
                }
            }

            $scope.layerSrc = $scope.layer.media.src.replace(/^(<.+)(>.+)$/, '$1 ng-load="onload($event)" $2');

            $scope.onload = function (e: Event) {
                const data = {
                    w: $scope.layer.w,
                    h: $scope.layer.h,
                    target: (e.target as HTMLElement).closest('article')
                }
                $scope.onResize(data);
            }

            $scope.isVideoFunc = () => {
                let videoRegex = /(youtube)|(youtu\.be)|(dailymotion)|(dai\.ly)|(vimeo)/;
                return $scope.layer.media.src.match(videoRegex) ? 'true' : '';
            };

            // Closest polyfill for IE (from https://developer.mozilla.org/fr/docs/Web/API/Element/closest)
            if (!Element.prototype.matches)
                Element.prototype.matches = (Element.prototype as any).msMatchesSelector ||
                                            Element.prototype.webkitMatchesSelector;

            if (!Element.prototype.closest)
                Element.prototype.closest = function(s) {
                    var el = this;
                    if (!document.documentElement.contains(el)) return null;
                    do {
                        if (el.matches(s)) return el;
                        el = el.parentElement || el.parentNode;
                    } while (el !== null && el.nodeType == 1);
                    return null;
                };

        }],
        controllerAs: '$ctrl',
        template: `
        <placed-block draggable resizable draggable-prevent-scroll class="clip media adaptable scrapbook-layer-video"
            resize-thickness="[[display.resizeThickness]]" preserve-ratio="[[isVideoFunc()]]"
            x="layer.x" y="layer.y" w="layer.w" h="layer.h" z="layer.z"
        >
            <i class="close" ng-click="removeLayer(layer)"></i>
            <div compile="layerSrc"></div>
            <div class="absolute"></div>
            <div class="resize"><i class="resize-full" style="pointer-events: none;"></i></div>
        </placed-block>
        `
    };
});
