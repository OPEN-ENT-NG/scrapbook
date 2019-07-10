import { ng, ui } from "entcore";
import { LayerModel } from "../controllers/commons";

/**
 * Editor text Layer component that handles an reference to its own LayerModel
 */

export interface EditorTextLayerScope {
    layer: LayerModel;
    removeLayer: (layer: LayerModel) => void;
    moveToTop: (layer: LayerModel) => void;
    display: {
        resizeThickness?: number;
    }
    isFocused: boolean;
}

export const scrapbookEditorTextLayerDirective = ng.directive('scrapbookEditorTextLayer', () => {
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

            $scope.isFocused = false;

            $scope.$on("editor-focus", (e: Event, data: {target: Element}) => {
                // Here we have to call this two time to make this work. IDK why.
                $scope.moveToTop($scope.layer);
                $scope.moveToTop($scope.layer);
                $scope.isFocused = true;
                $scope.$safeApply();
                (data.target.closest('article.editor-media') as HTMLElement).style.cursor = 'initial';
            })
            $scope.$on("editor-blur", (e: Event, data: {target: Element}) => {
                const children = data.target.children;
                for (let i = 0; i < children.length; i++) {
                    if (children[i].tagName === 'DIV') {
                        children[i].scrollTo(0, 0);
                    }
                }
                $scope.isFocused = false;
                $scope.$safeApply();
            })
        }],
        controllerAs: '$ctrl',
        template: `
        <placed-block draggable resizable ng-attr-draggable="[[!isFocused ? '' : false]]" ng-attr-resizable="[[!isFocused ? '' : false]]"
            draggable-prevent-scroll resize-thickness="[[display.resizeThickness]]"
            class="clip media adaptable editor-media scrapbook-layer-text"
            x="layer.x" y="layer.y" w="layer.w" h="layer.h" z="layer.z"
            style="min-width: 112px"
        >
            <i class="close" ng-click="removeLayer(layer)"></i>
            <editor inline ng-model="layer.media.src" confirm-focus></editor>
            <div class="resize" ng-if="!isFocused"><i class="resize-full" style="pointer-events: none;"></i></div>
        </placed-block>
        `
    };
});
