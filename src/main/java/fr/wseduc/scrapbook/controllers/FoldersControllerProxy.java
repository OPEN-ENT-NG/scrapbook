package fr.wseduc.scrapbook.controllers;

import fr.wseduc.rs.*;
import fr.wseduc.scrapbook.filters.FolderOwner;
import fr.wseduc.webutils.http.BaseController;
import fr.wseduc.webutils.security.SecuredAction;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.entcore.common.explorer.to.FolderResponse;
import org.entcore.common.http.filter.ResourceFilter;
import org.vertx.java.core.http.RouteMatcher;

import java.util.Map;

public class FoldersControllerProxy extends BaseController implements FoldersController {
    private final FoldersController controller;

    public FoldersControllerProxy(final FoldersController controller) {
        this.controller = controller;
    }

    @Override
    public void init(Vertx vertx, JsonObject config, RouteMatcher rm,
                     Map<String, SecuredAction> securedActions) {
        super.init(vertx, config, rm, securedActions);
        this.controller.init(vertx, config, rm, securedActions);
    }
    @Override
    public JsonObject adapt(final FolderResponse response){
        return new JsonObject();
    }

    @Override
    @Get("folder/list/:filter")
    @ApiDoc("List all user folders.")
    @fr.wseduc.security.SecuredAction("scrapbook.listFolders")
    public void list(HttpServerRequest request) {
        this.controller.list(request);
    }

    @Override
    @Post("folder")
    @ApiDoc("Add folder.")
    @fr.wseduc.security.SecuredAction("scrapbook.createFolder")
    public void add(HttpServerRequest request) {
        this.controller.add(request);
    }

    @Override
    @Put("folder/:id")
    @ApiDoc("Update folder by id.")
    @ResourceFilter(FolderOwner.class)
    public void update(HttpServerRequest request) {
        this.controller.update(request);
    }

    @Override
    @Delete("folder/:id")
    @ApiDoc("Delete folder by id.")
    @ResourceFilter(FolderOwner.class)
    public void delete(HttpServerRequest request) {
        this.controller.delete(request);
    }
}
