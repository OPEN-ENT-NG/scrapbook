import { ng } from "entcore";
import { LayerModel } from "../controllers/commons";

/**
 * Editor text Layer component that handles an reference to its own LayerModel
 */

export interface EditorTextLayerScope {
    layer: LayerModel;
    removeLayer: (layer: LayerModel) => void;
    moveToTop: (layer: LayerModel) => void;
}

export const scrapbookEditorTextLayerDirective = ng.directive('scrapbookEditorTextLayer', () => {
    return {
        restrict: 'E',
        scope: {
            layer: '=',
            removeLayer: '=',
            moveToTop: '='
        },
        controller: ["$scope", function($scope) {
            $scope.$on("editor-focus", (e: Event, data: {target: Element}) => {
                // Here we have to call this two time to make this work. IDK why.
                $scope.moveToTop($scope.layer);
                $scope.moveToTop($scope.layer);
                $scope.$apply();
            })
        }],
        controllerAs: '$ctrl',
        template: `
        <placed-block draggable resizable draggable-prevent-scroll
            class="clip media adaptable editor-media"
            x="layer.x" y="layer.y" w="layer.w" h="layer.h" z="layer.z"
        >
            <i class="close" ng-click="removeLayer(layer)"></i>
            <editor inline ng-model="layer.media.src" confirm-focus></editor>
            <div class="resize"><i class="resize-full" style="pointer-events: none;"></i></div>
        </placed-block>
        `
    };
});
