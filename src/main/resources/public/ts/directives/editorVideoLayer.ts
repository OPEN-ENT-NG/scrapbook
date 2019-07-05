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
                const iframeElement = (data.target as Element).querySelector('iframe');
                if (iframeElement) {
                    iframeElement.setAttribute('width', data.w);
                    iframeElement.setAttribute('height', data.h);
                    $scope.layer.media.src = $scope.layer.media.src.replace(/(<iframe.+width=")(\d+)(")/i, `$1${data.w}$3`);
                    $scope.layer.media.src = $scope.layer.media.src.replace(/(<iframe.+height=")(\d+)(")/i, `$1${data.h}$3`);
                }
            });

            $scope.isVideoFunc = () => {
                let videoRegex = /(youtube)|(youtu\.be)|(dailymotion)|(dai\.ly)|(vimeo)/;
                return $scope.layer.media.src.match(videoRegex) ? 'true' : '';
            };

        }],
        controllerAs: '$ctrl',
        template: `
        <placed-block draggable resizable draggable-prevent-scroll class="clip media adaptable scrapbook-layer-video"
            resize-thickness="[[display.resizeThickness]]" preserve-ratio="[[isVideoFunc()]]"
            x="layer.x" y="layer.y" w="layer.w" h="layer.h" z="layer.z"
        >
            <i class="close" ng-click="removeLayer(layer)"></i>
            <div bind-html="layer.media.src"></div>
            <div class="absolute"></div>
            <div class="resize"><i class="resize-full" style="pointer-events: none;"></i></div>
        </placed-block>
        `
    };
});
