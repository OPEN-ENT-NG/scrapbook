package fr.wseduc.scrapbook.controllers;

import fr.wseduc.scrapbook.Scrapbook;
import fr.wseduc.scrapbook.explorer.ScrapbookExplorerPlugin;
import fr.wseduc.webutils.http.BaseController;
import fr.wseduc.webutils.http.Renders;
import fr.wseduc.webutils.request.RequestUtils;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.apache.commons.lang3.math.NumberUtils;
import org.entcore.common.explorer.to.FolderDeleteRequest;
import org.entcore.common.explorer.to.FolderListRequest;
import org.entcore.common.explorer.to.FolderResponse;
import org.entcore.common.explorer.to.FolderUpsertRequest;
import org.entcore.common.user.UserUtils;

import java.util.Arrays;

public class FoldersControllerExplorer extends BaseController implements FoldersController {
    private final Vertx vertx;
    private final ScrapbookExplorerPlugin plugin;
    public FoldersControllerExplorer(final Vertx vertx, final ScrapbookExplorerPlugin plugin) {
        this.vertx = vertx;
        this.plugin = plugin;
    }

    @Override
    public JsonObject adapt(final FolderResponse response){
        final JsonObject owner = new JsonObject().put("userId",response.getOwnerUserId()).put("displayName", response.getOwnerUserName());
        final JsonObject folder = new JsonObject();
        folder.put("created", new JsonObject().put("$date", response.getCreated()));
        folder.put("modified", new JsonObject().put("$date", response.getModified()));
        folder.put("name", response.getName());
        folder.put("owner", owner);
        folder.put("ressourceIds",new JsonArray(response.getEntResourceIds()));
        folder.put("id", response.getId());
        folder.put("_id", response.getId().toString());
        folder.put("trashed", response.getTrashed());
        if(response.getParentId() != null){
            folder.put("parentId", response.getParentId().toString());
        }else{
            folder.put("parentId", "root");
        }
        return folder;
    }

    @Override
    public void list(HttpServerRequest request) {
        UserUtils.getAuthenticatedUserInfos(this.vertx.eventBus(), request).onSuccess(user -> {
            plugin.listFolder(user, new FolderListRequest(user, Scrapbook.APPLICATION)).onComplete(result -> {
                if(result.succeeded()){
                    final JsonArray folders = new JsonArray();
                    for(final FolderResponse response : result.result()){
                        folders.add(this.adapt(response));
                    }
                    Renders.renderJson(request, folders);
                }else{
                    Renders.renderError(request, new JsonObject().put("error", result.cause().getMessage()));
                }
            });
        });
    }

    @Override
    public void add(HttpServerRequest request) {
        RequestUtils.bodyToJson(request, data -> {
            UserUtils.getAuthenticatedUserInfos(this.vertx.eventBus(), request).onSuccess(user -> {
                final Object parentId = data.getValue("parentId");
                final String name = data.getString("name");
                final Long safeParentId = parentId != null ? NumberUtils.toLong(parentId.toString()) : null;
                plugin.upsertFolder(user, new FolderUpsertRequest(user, safeParentId, Scrapbook.APPLICATION, name)).onComplete(result -> {
                    if (result.succeeded()) {
                        Renders.renderJson(request, this.adapt(result.result()));
                    } else {
                        Renders.renderError(request, new JsonObject().put("error", result.cause().getMessage()));
                    }
                });
            });
        });
    }

    @Override
    public void update(HttpServerRequest request) {
        RequestUtils.bodyToJson(request, data-> {
            UserUtils.getAuthenticatedUserInfos(this.vertx.eventBus(), request).onSuccess(user -> {
                final Object parentId = data.getValue("parentId");
                final Long safeParentId = parentId != null ? NumberUtils.toLong(parentId.toString()) : null;
                final Boolean trashed = data.getBoolean("trashed");
                final String id = request.params().get("id");
                final Long safeId = NumberUtils.toLong(id);
                final String name = data.getString("name");
                plugin.upsertFolder(user, new FolderUpsertRequest(user, safeId, safeParentId, trashed, Scrapbook.APPLICATION, name)).onComplete(result -> {
                    if(result.succeeded()){
                        Renders.renderJson(request, this.adapt(result.result()));
                    }else{
                        Renders.renderError(request, new JsonObject().put("error", result.cause().getMessage()));
                    }
                });
            });
        });
    }

    @Override
    public void delete(HttpServerRequest request) {
        UserUtils.getAuthenticatedUserInfos(this.vertx.eventBus(), request).onSuccess(user -> {
            final String id = request.params().get("id");
            final Long safeId = NumberUtils.toLong(id);
            plugin.deleteFolder(user, new FolderDeleteRequest(user, Arrays.asList(safeId),Scrapbook.APPLICATION)).onComplete(result -> {
                if(result.succeeded()){
                    Renders.noContent(request);
                }else{
                    Renders.renderError(request, new JsonObject().put("error", result.cause().getMessage()));
                }
            });
        });
    }
}