package fr.wseduc.scrapbook.controllers;

import fr.wseduc.bus.BusAddress;
import fr.wseduc.scrapbook.Scrapbook;
import fr.wseduc.rs.*;
import fr.wseduc.scrapbook.services.FolderService;
import fr.wseduc.scrapbook.services.FolderServiceMongoImpl;
import fr.wseduc.scrapbook.services.ScrapbookService;
import fr.wseduc.scrapbook.services.ScrapbookServiceMongoImpl;
import fr.wseduc.security.ActionType;
import fr.wseduc.security.SecuredAction;
import fr.wseduc.webutils.Either;
import org.entcore.common.http.filter.ResourceFilter;
import fr.wseduc.scrapbook.filters.FolderOwner;
import org.entcore.common.mongodb.MongoDbControllerHelper;
import org.entcore.common.user.UserInfos;
import org.entcore.common.user.UserUtils;
import org.vertx.java.core.Handler;
import org.vertx.java.core.Vertx;
import org.vertx.java.core.http.HttpServerRequest;
import org.vertx.java.core.http.RouteMatcher;
import org.vertx.java.core.json.JsonObject;
import org.vertx.java.platform.Container;

import java.util.List;
import java.util.Map;

import static org.entcore.common.bus.BusResponseHandler.busResponseHandler;
import static org.entcore.common.http.response.DefaultResponseHandler.defaultResponseHandler;

public class FolderController extends MongoDbControllerHelper {

	private final FolderService folderService;
	private final ScrapbookService scrapbookService;

	public FolderController(String folderCollection, String scrapbookCollection) {
		super(folderCollection);
		this.folderService = new FolderServiceMongoImpl(folderCollection);
		this.scrapbookService = new ScrapbookServiceMongoImpl(scrapbookCollection);
	}

	@Override
	public void init(Vertx vertx, Container container, RouteMatcher rm,
					 Map<String, fr.wseduc.webutils.security.SecuredAction> securedActions) {
		super.init(vertx, container, rm, securedActions);
	}

	@Override
	@Get("folder/list/:filter")
	@ApiDoc("List all user folders.")
	public void list(HttpServerRequest request) {
		super.list(request);
	}

	@Post("folder")
	@ApiDoc("Add folder.")
	@SecuredAction("scrapbook.folders.add")
	public void add(HttpServerRequest request) {
		create(request);
	}

	@Override
	@Put("folder/:id")
	@ApiDoc("Update folder by id.")
	@ResourceFilter(FolderOwner.class)
	@SecuredAction(value = "scrapbook.manager", type = ActionType.RESOURCE)
	public void update(HttpServerRequest request) {
		super.update(request);
	}

	@Override
	@Delete("folder/:id")
	@ApiDoc("Delete folder by id.")
	@ResourceFilter(FolderOwner.class)
	@SecuredAction(value = "scrapbook.manager", type = ActionType.RESOURCE)
	public void delete(final HttpServerRequest request) {
		final String folderId = request.params().get("id");
		if(folderId == null || folderId.trim().isEmpty()){
			badRequest(request);
			return;
		}
		folderService.deleteFolder(folderId, new Handler<Either<String, JsonObject>>() {
			@Override
			public void handle(Either<String, JsonObject> event) {
				if(event.isRight()){
					scrapbookService.removeScrapbookFolder(folderId, defaultResponseHandler(request));
				}else{
					JsonObject error = new JsonObject().putString("error", event.left().getValue());
					renderJson(request, error, 400);
				}
			}
		});
	}
}
