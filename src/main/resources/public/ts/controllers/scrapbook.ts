import {
  _,
  ng,
  notify,
  ui,
  EditTrackingEvent,
  workspace,
  idiom,
} from "entcore";
import { scrapbook } from "../model/model";
import { LayersModel, ScrapBookModel, PageModel } from "./commons";
import { MainControllerScope } from "./main";

declare var jQuery;

const workspaceService = workspace.v2.service;
const MAX_ATTEMPT_RELOAD_PAGE = 3;
const DISPLAY_ERROR_TIME = 5000;
const DISPLAY_INFO_TIME = 1000;
const MAX_PAGES_TO_SHOW = 15;

export interface ScrapbookControllerScope extends MainControllerScope {
  $rootScope: any;
  display: {
    copyPage?: boolean;
    orderPages?: boolean;
    pickVideo?: boolean;
    resizeThickness?: number;
    editedImage: any;
    editImage: boolean;
  };
  media: {
    image?: string;
    background?: string;
    music?: string;
  };
  scrapbook: ScrapBookModel;
  layers: LayersModel;
  writeableScrapbooks: any[];
  printed: boolean;
  maxPages: number;
  //allPages: PageModel[]
  getPagesForSorting(): PageModel[];
  createOrGetNextPage(): Promise<void>;
  doCreateOrGetNextPage(): Promise<void>;
  copyPageIn(): void;
  newPage(): void;
  decrementerPage(): void;
  duplicatePage(): void;
  removePage(): void;
  previousPage(skipSavePage: boolean): void;
  nextPage(): void;
  applyOrder(): void;
  goToIndex(index?: number): void;
  goToInputIndex(oldValue?: number): void;
  openView(name: string, container: string): void;
  moveToTop(layer: any): void;
  removeLayer(layer: any): void;
  addTextLayer(): void;
  addImageLayer(): void;
  updateImageLayer(): void;
  addBackgroundImage(): void;
  deleteBackgroundImage(): void;
  hasBackgroundImage(): boolean;
  getBackgroundImageUrl(page: any): string;
  getBackgroundColor(page: any): string;
  getCoverColor(): string;
  openVideoDialog(): void;
  addAudioLayer(): void;
  showMaxPage(index: number): void;
  editScrapbook(nbAttempts?: number): void;
  editScrapbook(nbAttempts?: number, force?: boolean): void;
  viewScrapbook(): void;
  editCurrentScrapbook(): void;
  removeIcon(): void;
  closeInfos(): Promise<void>;
  saveScrapbook(): Promise<void>;
  saveScrapbookPage(pageIndex?: number, silent?: boolean, ignoreLock?: boolean): Promise<void>;
  saveScrapbookForOrder(): Promise<void>;
  shareScrapbook(): void;
  openPagesReorderDialog(): void;
  openCopyPageDialog(): void;
  refreshImage(layer): void;
  clean(layer): void;
  onClose(): void;
  testPages: any;
  dropCallback: any;
  logListEvent: any;
  safeApply: any;
  $parent: any;
  $apply: any;
  $destroy: any;
  $watch: any;
  $on: any;
  $refs: any;
  editing: boolean;
  loadCurrentPage(): void;
  swithToEditionModeIfLockOwned(): void;
  userPromise: Promise<any>;
  onKeepAliveInterrupted(shouldReloadPage: boolean, nbAttempts: number): void;
  quitEditionMode(): void;
  doSavePageAndEndModification(): Promise<void>;
  saving: boolean;
}
/**
 * Translate a message, inject parameters if they are present and notify the user.
 * @param {message} Message to translate. It can be a simple i18n key or a structured object with a key and its parameters.
 * @param {level} info, error, success
 **/
function notifyMessageWithParameters(
  $scope: ScrapbookControllerScope,
  message: any,
  level: string = "error"
) {
  if (typeof message === "string") {
    const timeout = message === "lock.not.owned.bytab" ? 5000 : undefined;
    if (message === "lock.not.owned.bytab") {
      $scope.openView("confirm-lock-bytab", "lightbox");
      $scope.$rootScope.forceLockForTab = function () {
        $scope.openView("", "lightbox");
        $scope.editScrapbook(0, true);
      };
    } else if (message !== "save.in.progress") {
      notify[level](message, timeout);
    } else {
      notify[level](message);
    }
  } else if (
    message.hasOwnProperty("response") &&
    message.response.hasOwnProperty("status")
  ) {
    notify[level]("scrapbook.save.error");
  } else {
    let messageObject = <{ key: string; parameters: [string] }>message;
    let messageWithParams = idiom.translate(messageObject.key);
    const parameters = messageObject.parameters || [];
    for (let i = 0; i < parameters.length; i++) {
      messageWithParams = messageWithParams.replace(
        "{" + i + "}",
        parameters[i]
      );
    }
    const timeout = level === "error" ? DISPLAY_ERROR_TIME : null;
    notify[level](messageWithParams, timeout);
  }
}

export let scrapbookController = ng.controller("ScrapbookController", [
  "$scope",
  "$rootScope",
  "$http",
  "route",
  "model",
  ($scope: ScrapbookControllerScope, $rootScope, $http, route, model) => {
    $scope.$rootScope = $rootScope;
    let params = new URLSearchParams(document.location.search);
    let scrapbookView = !!params.get('fullscreen') ? "viewer-fullscreen" : "viewer";
    route({
      printScrapbook: function (params) {
        $scope.scrapbook = new scrapbook.Scrapbook({ _id: params.scrapbookId });
        $scope.scrapbook.get();
        $scope.scrapbook.on("pages.change", function () {
          $scope.$apply("pages");
          setTimeout(() => {
            const imgs = jQuery(document).find("img").toArray();
            for (let img of imgs) {
              img.onerror = () => {
                img.error = true;
              };
            }
            const isComplete = (img) => {
              return img.complete || (img.context && img.context.complete);
            };
            $scope.printed = false;
            const it = setInterval(() => {
              const pending = imgs.filter(
                (img) => !img.error && !isComplete(img)
              );
              if (pending.length == 0) {
                clearInterval(it);
                if (!$scope.printed) {
                  $scope.printed = true;
                  window.print();
                }
              }
            }, 100);
          }, 500);
        });
      },
      viewScrapbook: function (params) {
        model.on("set-scrapbook", () => {
          $scope.scrapbook = $rootScope.currentFolder.scrapbooks.current;
          $scope.scrapbook.pageIndex = 0;
          $scope.scrapbook.on("change", function () {
            var page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex);
            if (page) {
              $scope.layers = page.layers;
              $scope.safeApply("layers");
            }
          });
          if ($scope.scrapbook.pages) {
            $scope.scrapbook.trigger("change");
          }

          $scope.$parent.openView(scrapbookView, "scrapbook");
        });
      },
      includedView: function () {},
    });

    const loadCurrentUser = () => {
      if (!$scope.userPromise) {
        $scope.userPromise = new Promise((resolve, reject) => {
          $http.get("/userbook/api/person").then((data) => {
            resolve(data.data.result[0]);
          });
        });
      }
      return $scope.userPromise;
    };

    $scope.quitEditionMode = () => {
      $scope.editing = false;
      $scope.$parent.openView(scrapbookView, "scrapbook");
    };

    $scope.getPagesForSorting = () => {
      return $scope.scrapbook.pages.all.slice(0);
    };
    $scope.openCopyPageDialog = async function () {
      $scope.display.copyPage = true;
      // Init promises
      await Promise.all([
        new Promise((resolve, reject) => {
          model.myScrapbooks.scrapbooks.on("sync", () => {
            resolve(null);
          });
          model.myScrapbooks.sync();
        }),
        new Promise((resolve, reject) => {
          model.sharedScrapbooks.scrapbooks.on("sync", () => {
            resolve(null);
          });
          model.sharedScrapbooks.sync();
        }),
      ]);
      // Compute writable scrapbooks
      $scope.writeableScrapbooks = model.myScrapbooks.scrapbooks.all.concat(
        model.sharedScrapbooks.scrapbooks.all.filter(function (scrapbook) {
          return scrapbook.myRights.contrib;
        })
      );
      // Remove the current scrapbook from the list
      for (let i = $scope.writeableScrapbooks.length; i-- > 0; )
        if ($scope.writeableScrapbooks[i]._id == $scope.scrapbook._id)
          $scope.writeableScrapbooks.splice(i, 1);
      $scope.safeApply();
    };

    if ($rootScope.currentFolder) {
      $scope.scrapbook = $rootScope.currentFolder.scrapbooks.current;

      $scope.scrapbook.on("change", function () {
        var page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex);
        const layers = page ? page.layers : <LayersModel>{};
        $scope.layers = page.layers = layers;
        // reset guard object to avoid guard modal after resetting layers
        $scope.scrapbook.guardObjectReset();
        $scope.safeApply("layers");
      });
      if ($scope.scrapbook.pages) {
        $scope.scrapbook.trigger("change");
      }

      $scope.$parent.openView(scrapbookView, "scrapbook");
    }
    $scope.safeApply = function (fn?) {
      const phase = this.$root && this.$root.$$phase;
      if (phase == "$apply" || phase == "$digest") {
        if (fn && typeof fn === "function") {
          fn();
        }
      } else {
        this.$apply(fn);
      }
    };
    $scope.createOrGetNextPage = function () {
      if ($scope.editing && $scope.saving) {
        return Promise.reject("save.in.progress");
      }
      let promiseCreatedOrGotten;
      if ($scope.editing) {
        $scope.saving = true;
        promiseCreatedOrGotten = $scope
          .saveScrapbookPage()
          .then(() =>
            $scope.scrapbook.endPageModification($scope.scrapbook.pageIndex)
          )
          .then(() => $scope.doCreateOrGetNextPage())
          .catch((err) => notify.error(err))
          .finally(() => ($scope.saving = false));
      } else {
        promiseCreatedOrGotten = $scope.doCreateOrGetNextPage();
      }
      return promiseCreatedOrGotten;
    };

    $scope.doCreateOrGetNextPage = function () {
      let promise;
      // If there is no page we create the first one, otherwise we create the next (so pageIndex + 1)
      const newPageIndex = $scope.scrapbook.pageIndex + 1;
      let page = $scope.scrapbook.getPage(newPageIndex);
      if (page) {
        $scope.scrapbook.pageIndex = newPageIndex;
        $scope.loadCurrentPage();
        promise = Promise.resolve();
      } else {
        promise = $scope.scrapbook.createNewPage(newPageIndex).then(() => {
          $scope.scrapbook.pageIndex = newPageIndex;
          $scope.loadCurrentPage();
        });
      }
      return promise;
    };

    $scope.copyPageIn = function () {
      notify.info("copy.page.done");
      _.where($scope.writeableScrapbooks, { selected: true }).forEach(function (
        book
      ) {
        let page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex);
        page = JSON.parse(JSON.stringify(page));
        page.index = null;
        page.id = null;
        book.doSavePage(page);
      });

      $scope.display.copyPage = false;
    };

    $scope.newPage = function () {
      let savePagePromise;
      if ($scope.editing) {
        savePagePromise = $scope
          .saveScrapbookPage()
          .then(() =>
            $scope.scrapbook.endPageModification($scope.scrapbook.pageIndex)
          );
      } else {
        savePagePromise = Promise.resolve();
      }
      return savePagePromise
        .then(() => {
          $scope.scrapbook
            .newPage()
            .then(() => {
              $scope.goToIndex($scope.scrapbook.pageIndex + 1);
              $scope.safeApply();
              $scope.editScrapbook();
            })
            .catch((err) => notifyMessageWithParameters($scope, err));
        })
        .catch((err) => notifyMessageWithParameters($scope, err));
    };

    $scope.showMaxPage = function (index) {
      if (index < MAX_PAGES_TO_SHOW) {
        $scope.maxPages = index;
      } else {
        $scope.maxPages = MAX_PAGES_TO_SHOW;
      }
    };

    $scope.duplicatePage = function () {
      $scope.scrapbook
        .duplicatePage($scope.scrapbook.pageIndex)
        .then(() => {
          $scope.goToIndex($scope.scrapbook.pageIndex + 1);
          $scope.safeApply();
        })
        .catch((err) => notifyMessageWithParameters($scope, err));
    };
    $scope.removePage = function (callback?: () => void) {
      $scope.openView("confirm-remove", "lightbox");
      $rootScope.confirm = function () {
        $scope.scrapbook
          .removePage($scope.scrapbook.pageIndex)
          .then(() => {
            // dont consider it has manual change
            $scope.scrapbook.guardObjectReset()
            $scope.quitEditionMode()
            $scope.openView("", "lightbox");
            notify.success("scrapbook.page.delete.success");
            if ($scope.scrapbook.pageIndex === 1) {
              // If there is no page before we will stay on the first page...
              // if there is a next page
              if ($scope.scrapbook.pages.length() >= 1) {
                $scope.loadCurrentPage();
              } else {
                // There is no pages left so we quit edition mode and display the cover
                $scope.scrapbook.pageIndex = 0;
                $scope.quitEditionMode();
                $scope.loadCurrentPage();
              }
            } else {
              $scope.previousPage(true);
            }
            $scope.safeApply();
            callback && callback();
          })
          .catch((err) => {
            notify.error("scrapbook.page.delete.error");
          });
      };
    };

    $scope.previousPage = function (skipSavePage: boolean = false) {
      if ($scope.editing && $scope.saving) {
        return Promise.reject("save.in.progress");
      }
      if ($scope.scrapbook.pageIndex > 0) {
        if ($scope.editing) {
          $scope.saving = true;
          let maybeSavePage;
          if (skipSavePage) {
            maybeSavePage = Promise.resolve();
            $scope.decrementerPage();
          } else {
            maybeSavePage = $scope
              .saveScrapbookPage()
              .then(() =>
                $scope.scrapbook.endPageModification($scope.scrapbook.pageIndex)
              );
            maybeSavePage
              .then(() => {
                $scope.decrementerPage();
              })
              .finally(() => ($scope.saving = false));
          }
        } else {
          $scope.scrapbook.pageIndex--;
          $scope.loadCurrentPage();
        }
      }
    };

    $scope.decrementerPage = function () {
      $scope.scrapbook.pageIndex--;
      if ($scope.scrapbook.pageIndex === 0) {
        $scope.quitEditionMode();
        $scope.safeApply();
      }
      $scope.loadCurrentPage();
    };

    $scope.nextPage = function () {
      if ($scope.editing) {
        $scope.scrapbook.endPageModification($scope.scrapbook.pageIndex);
      }
      if ($scope.scrapbook.pageIndex < $scope.scrapbook.pages.length()) {
        $scope.scrapbook.pageIndex++;
        $scope.loadCurrentPage();
      }
    };

    $scope.loadCurrentPage = function () {
      const page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex);
      if (page) {
        $scope.layers = page.layers;
      } else {
        $scope.layers = new scrapbook.Page().layers;
      }
      if ($scope.editing) {
        $scope.editScrapbook();
      } else {
        $scope.swithToEditionModeIfLockOwned();
      }
    };
    $scope.applyOrder = function () {
      $scope.display.orderPages = false;
      $scope.scrapbook.pages.all = $scope.scrapbook.pages.all.sort(
        (p1, p2) => p1.index - p2.index
      );
      $scope.scrapbook.pages.forEach((p, i) => (p.index = i + 1));
      $scope.goToIndex($scope.scrapbook.pageIndex);
      $scope.scrapbook.guardObjectReset();
    };

    $scope.goToInputIndex = function (oldValue) {
      const currentlyOpenedPage = parseInt(oldValue as any);
      $scope.scrapbook.pageIndex = parseInt($scope.scrapbook.pageIndex as any);
      if ($scope.editing) {
        $scope
          .saveScrapbookPage(currentlyOpenedPage, true)
          .then(() => $scope.scrapbook.endPageModification(currentlyOpenedPage))
          .then(() => {
            if ($scope.scrapbook.pageIndex === 0) {
              $scope.quitEditionMode();
              $scope.goToIndex();
              $scope.safeApply();
            } else {
              $scope.editScrapbook();
            }
          })
          .catch((err) => {
            $scope.quitEditionMode();
            $scope.goToIndex();
            $scope.safeApply();
          });
      } else {
        $scope.goToIndex();
        $scope.safeApply();
      }
    };

    $scope.goToIndex = function (index) {
      if (index !== undefined) {
        $scope.scrapbook.pageIndex = index;
      }
      if ($scope.scrapbook.pageIndex < 0) {
        $scope.scrapbook.pageIndex = 0;
      }
      if ($scope.scrapbook.pageIndex >= $scope.scrapbook.pages.length()) {
        $scope.scrapbook.pageIndex = $scope.scrapbook.pages.length();
      }
      $scope.scrapbook.pageIndex =
        parseInt($scope.scrapbook.pageIndex as any) || 0;
      const page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex);
      if (page) {
        $scope.layers = page.layers;
        $scope.swithToEditionModeIfLockOwned();
      }
      $scope.showMaxPage(1);
    };

    $scope.swithToEditionModeIfLockOwned = function () {
      if (!$scope.editing) {
        const page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex);
        loadCurrentUser().then((me) => {
          if (page && page.lock && page.lock.ownerId === me.id) {
            $scope.editScrapbook();
          }
        });
      }
    };

    if ($rootScope.pageIndex !== undefined) {
      $scope.scrapbook.pageIndex = $scope.$parent.pageIndex;
      $scope.goToIndex();
    }

    $scope.moveToTop = function (layer) {
      $scope.layers.moveToTop(layer);
    };

    $scope.removeLayer = function (layer) {
      $scope.layers.remove(layer);
      $scope.scrapbook.onLayerRemoved();
    };

    $scope.addTextLayer = function () {
      var layer = new scrapbook.Layer("text");
      $scope.layers.addLayer(layer);
    };

    $scope.media = {};
    $scope.addImageLayer = function () {
      var image = $scope.media.image;
      var layer = new scrapbook.Layer("image");
      layer.media.src = image;
      $scope.layers.addLayer(layer);
    };

    $scope.addBackgroundImage = function () {
      var image = $scope.media.background;
      $scope.scrapbook.getPage($scope.scrapbook.pageIndex).background = image;
    };

    $scope.deleteBackgroundImage = function () {
      $scope.scrapbook.getPage($scope.scrapbook.pageIndex).background =
        undefined;
    };

    $scope.hasBackgroundImage = function () {
      return !!$scope.scrapbook.getPage($scope.scrapbook.pageIndex).background;
    };

    $scope.getBackgroundImageUrl = function (page) {
      if (page instanceof scrapbook.Page) {
        return (page as any).background
          ? "url(" + (page as any).background + ")"
          : "none";
      }
      if (typeof page === "undefined") page = $scope.scrapbook.pageIndex;
      return $scope.scrapbook.getPage(page).background
        ? "url(" + $scope.scrapbook.getPage(page).background + ")"
        : "none";
    };

    $scope.getBackgroundColor = function (page: any) {
      if (page instanceof scrapbook.Page) {
        return (page as any).backgroundColor
          ? (page as any).backgroundColor.toString()
          : "";
      }
      if (typeof page === "undefined") page = $scope.scrapbook.pageIndex;
      return $scope.scrapbook.getPage(page).backgroundColor
        ? $scope.scrapbook.getPage(page).backgroundColor.toString()
        : "";
    };

    $scope.getCoverColor = function () {
      return $scope.scrapbook.coverColor ? $scope.scrapbook.coverColor : "";
    };

    $scope.openVideoDialog = function () {
      $scope.display.pickVideo = true;
      $rootScope.confirm = function (videoSource) {
        $scope.display.pickVideo = false;
        var layer = new scrapbook.Layer("video");
        layer.media.src = videoSource;
        computeSizeVideoLayer(layer);
        $scope.layers.addLayer(layer);
      };
    };

    const computeSizeVideoLayer = (layer) => {
      // create tmp element
      let template = document.createElement("template");
      let templateIE;
      if (!template.content) {
        // For IE
        templateIE = document.createElement("div");
        templateIE.setAttribute("type", "x-template");
        templateIE.innerHTML = layer.media.src;
        template = undefined;
      } else {
        template.innerHTML = layer.media.src;
      }
      const mediaElement = template
        ? (template.content.firstChild as HTMLIFrameElement)
        : (templateIE.firstChild as HTMLIFrameElement);
      // get container element
      const container = document.querySelector(
        "section.scrapbook .drawing-zone"
      );
      // compute width & height
      const width = mediaElement.width || mediaElement.style.width;
      const height = mediaElement.height || mediaElement.style.height;
      if (width && height) {
        const widthPx = parseSizeToPx(
          String(width),
          container && container.clientWidth
        );
        const heightPx = parseSizeToPx(
          String(height),
          container && container.clientHeight
        );
        // "auto" or other non-numeric CSS values can't be resolved to a pixel size
        if (!isNaN(widthPx) && !isNaN(heightPx)) {
          layer.w = widthPx;
          layer.h = heightPx;
        }
      }
    };

    // parses a CSS size ("50%", "320px", "auto", ...) into a pixel value, or NaN if it can't be resolved
    const parseSizeToPx = (
      value: string,
      containerSize: number | undefined | null
    ): number => {
      const percentMatches = value.match(/(\d+(?:\.\d+)?)%/);
      if (percentMatches) {
        return containerSize
          ? (parseFloat(percentMatches[1]) / 100) * containerSize
          : NaN;
      }
      const pxMatches = value.match(/(\d+(?:\.\d+)?)/);
      return pxMatches ? parseFloat(pxMatches[1]) : NaN;
    };

    $scope.addAudioLayer = function () {
      var music = $scope.media.music;
      var layer = new scrapbook.Layer("audio");
      layer.media.src = music;
      $scope.layers.addLayer(layer);
    };

    $scope.editScrapbook = function (
      nbAttemptsEditScrapbook: number = 0,
      force = false
    ) {
      //enable tracking
      let onPageFetched;
      return new Promise<void>((resolve, reject) => {
        if ($scope.scrapbook.pageIndex === 0) {
          onPageFetched = $scope.createOrGetNextPage().then(() => {
            $scope.scrapbook.guardObjectReset(); //dont consider it as change
            $scope.scrapbook.trackingEvent.onCancel();
          });
        } else {
          onPageFetched = Promise.resolve();
        }
        onPageFetched
          .then(() => {
            $scope.scrapbook
              .startPageModification(
                $scope.scrapbook.pageIndex,
                (reload) =>
                  $scope.onKeepAliveInterrupted(
                    reload,
                    nbAttemptsEditScrapbook
                  ),
                force
              )
              .then(() => {
                var page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex);
                $scope.layers = page.layers;
                $scope.editing = true;
                $scope.scrapbook.trackingEvent.disabled = false;
                $rootScope.pageIndex = $scope.scrapbook.pageIndex;
                $scope.$parent.openView("editor", "scrapbook");
                resolve();
              })
              .catch((err) => {
                $scope.quitEditionMode();
                notifyMessageWithParameters($scope, err, "error");
                $scope.viewScrapbook();
                reject(err);
              });
          })
          .catch((err) => reject(err));
      });
    };

    $scope.onKeepAliveInterrupted = function (
      needPageReload: boolean,
      nbAttemptsEditScrapbook: number
    ) {
      let tryToEditSamePageAgain =
        needPageReload && nbAttemptsEditScrapbook < MAX_ATTEMPT_RELOAD_PAGE;
      if (tryToEditSamePageAgain) {
        $scope.editScrapbook(nbAttemptsEditScrapbook + 1);
      } else {
        $scope.quitEditionMode();
      }
    };

    $scope.viewScrapbook = function () {
      let saveScrapbookPromise: Promise<void>;
      if ($scope.editing) {
        if ($scope.scrapbook.guardObjectIsDirty()) {
          $scope.openView("confirm-quit-edition", "lightbox");
          $rootScope.confirm = function () {
            $scope.openView("", "lightbox");
            $scope.scrapbook.guardObjectReset();
            $scope.doSavePageAndEndModification();
          };
        } else {
          $scope.doSavePageAndEndModification();
        }
      } else {
        $scope.scrapbook.trackingEvent.disabled = true;
        $rootScope.pageIndex = $scope.scrapbook.pageIndex;
        $scope.quitEditionMode();
      }
    };

    $scope.doSavePageAndEndModification = function () {
      return $scope.scrapbook
        .endPageModification($scope.scrapbook.pageIndex)
        .then(() => {
          $scope.scrapbook.trackingEvent.disabled = true;
          $rootScope.pageIndex = $scope.scrapbook.pageIndex;
          $scope.quitEditionMode();
        })
        .catch((err) => {
          if (err === "scrapbook.page.save.error") {
            $scope.scrapbook.trackingEvent.disabled = true;
            $rootScope.pageIndex = $scope.scrapbook.pageIndex;
            $scope.scrapbook.guardObjectReset();
            $scope.quitEditionMode();
          } else {
            notifyMessageWithParameters($scope, err);
          }
        });
    };

    $scope.editCurrentScrapbook = function () {
      const scrapbook = $scope.scrapbook;
      window.location.hash = "/edit-scrapbook/" + scrapbook._id;
    };

    $scope.removeIcon = function () {
      $scope.scrapbook.removeIcon();
    };

    $scope.closeInfos = async function () {
      $scope.scrapbook.guardObjectReset();
      $scope.scrapbook.trackingEvent.onCancel();
      $scope.setFullscreenable(true);
      window.history.back();
      //HACK => angularjs not triggering route action on back
      if ((window.location.hash || "").indexOf("view-scrapbook") > -1) {
        $scope.openView(scrapbookView, "scrapbook");
      } else {
        $scope.currentFolder.deselectAll();
        $scope.openView("library/library", "main");
      }
    };

    $scope.saveScrapbook = function (silent: boolean = false) {
      $scope.scrapbook.trackingEvent.onStop();
      let promise = $scope.scrapbook.save(
        function () {
          if (!silent) notify.info("scrapbook.saved");
          $scope.scrapbook.trackingEvent.onFinish(true);
        },
        function (err) {
          if (!silent) notify.error("scrapbook.save.error");
          $scope.scrapbook.trackingEvent.onFinish(false);
        }
      );
      return promise;
    };

    $scope.saveScrapbookPage = function (
      pageIndex: number = -1,
      silent: boolean = false,
      ignoreLock: boolean = false
    ) {
      $scope.scrapbook.trackingEvent.onStop();
      let promise = new Promise<void>((resolve, reject) => {
        // update layers before save
        var page = $scope.scrapbook.getPage($scope.scrapbook.pageIndex);
        if(page){
          page.layers = $scope.layers;
        }
        // save it
        $scope.scrapbook
          .savePage(pageIndex < 0 ? $scope.scrapbook.pageIndex : pageIndex, ignoreLock)
          .then(() => {
            if (!silent) notify.info("scrapbook.page.saved", DISPLAY_INFO_TIME);
            $scope.scrapbook.trackingEvent.onFinish(true);
            resolve();
          })
          .catch((err) => {
            if (!silent) {
              if (typeof err === "string") {
                // if the error is related to the lock, we suggest to force the save
                if(!ignoreLock){
                  if(err.indexOf("lock") > -1 || err.indexOf("version") > -1){
                    $scope.openView("confirm-ignore-lock", "lightbox");
                    $scope.$rootScope.saveScrapbookPageAndIgnoreLock = function () {
                      $scope.openView("", "lightbox");
                      $scope.saveScrapbookPage(-1, false, true);
                    };
										resolve();
                    $scope.safeApply()
                    return;
                  }
                }
                // check if the error is related to the lock
                if (
                  err === "Internal server error" ||
                  err === "lock.not.owned" ||
                  err === "already.locked"
                ) {
                  notify.error("scrapbook.page.save.error");
                } else {
                  notify.error(err);
                }
              } else {
                notify.error("scrapbook.page.save.error");
              }
            }
            if (typeof err === "string") {
              if (
                err === "scrapbook.page.not.found" ||
                err == "scrapbook.page.already.locked"
              ) {
                $scope.quitEditionMode();
                $scope.goToIndex();
              }
            }
            $scope.scrapbook.trackingEvent.onFinish(false);
            reject(err);
          });
      });
      return promise;
    };

    $scope.saveScrapbookForOrder = async function () {
      try {
        $scope.scrapbook.trackingEvent.onStop();
        let incIndex: boolean = $scope.scrapbook.pages.all[0].index === 0;
        if (incIndex) {
          $scope.scrapbook.pages.forEach((p, i) => p.index++);
        }
        $scope.scrapbook
          .savePageOrder()
          .then(() => {
            $scope.scrapbook.guardObjectReset();
            $scope.scrapbook.trackingEvent.onFinish(true);
          })
          .catch((err) => notify.error("scrapbook.save.error")); // TODO JBE check error code
      } catch (e) {
        $scope.scrapbook.trackingEvent.onFinish(false);
        throw e;
      }
    };

    $scope.shareScrapbook = function () {
      $rootScope.shared = [$scope.scrapbook];
      $scope.openView("share", "lightbox");
    };

    $scope.openPagesReorderDialog = function () {
      $scope.display.orderPages = true;
      //$scope.allPages = $scope.getPagesForSorting().sort((a,b) => a.index - b.index);
    };

    $scope.onClose = function () {
      $scope.display.editImage = false;
      $scope.display.editedImage = {};
    };

    $scope.refreshImage = function (layer) {
      let timestamp = new Date().getTime();
      layer.media.src = layer.media.src + "?" + timestamp;
      $scope.safeApply();
    };

    const setResizeThickness = () => {
      $scope.display.resizeThickness = ui.breakpoints.checkMaxWidth("tablette")
        ? 50
        : undefined;
      $scope.safeApply();
    };

    setResizeThickness();
    loadCurrentUser();
    // window.addEventListener('resize', setResizeThickness);

    // #18239 Refresh if a link targets the window itself instead of new tab
    $scope.$on("$locationChangeSuccess", function () {
      $scope.$parent.safeApply();
    });

    $scope.$on("$destroy", function () {
      if ($scope.scrapbook) {
        $scope.scrapbook.stopKeepAlive();
        $scope.scrapbook.endPageModification($scope.scrapbook.pageIndex);
      }
    });
    $scope.saving = false;
  },
]);
