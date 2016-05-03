package fr.wseduc.scrapbook.controllers;

import static org.entcore.common.http.response.DefaultResponseHandler.arrayResponseHandler;
import static org.entcore.common.http.response.DefaultResponseHandler.defaultResponseHandler;
import fr.wseduc.rs.Delete;
import fr.wseduc.rs.Get;
import fr.wseduc.rs.Post;
import fr.wseduc.rs.Put;
import fr.wseduc.scrapbook.Scrapbook;
import fr.wseduc.scrapbook.services.ScrapbookService;
import fr.wseduc.scrapbook.services.ScrapbookServiceMongoImpl;
import fr.wseduc.security.ActionType;
import fr.wseduc.security.SecuredAction;
import fr.wseduc.webutils.Either;
import fr.wseduc.webutils.request.RequestUtils;

import org.entcore.common.events.EventStore;
import org.entcore.common.events.EventStoreFactory;
import org.entcore.common.mongodb.MongoDbControllerHelper;
import org.entcore.common.user.UserInfos;
import org.entcore.common.user.UserUtils;
import org.vertx.java.core.Handler;
import org.vertx.java.core.http.HttpServerRequest;
import org.vertx.java.core.json.JsonArray;
import org.vertx.java.core.json.JsonObject;

public class ScrapbookController extends MongoDbControllerHelper {

	//Computation service
	private final ScrapbookService scrapbookService;
	private EventStore eventStore;
	private enum ScrapbookEvent { ACCESS }

	//Permissions
	private static final String
		read_only 			= "scrapbook.view",
		modify 				= "scrapbook.create",
		print				= "scrapbook.print",
		manage_ressource	= "scrapbook.manager",
		contrib_ressource	= "scrapbook.contrib",
		view_ressource		= "scrapbook.read";

	public ScrapbookController(String collection) {
		super(collection);
		scrapbookService = new ScrapbookServiceMongoImpl(collection);
		eventStore = EventStoreFactory.getFactory().getEventStore(Scrapbook.class.getSimpleName());
	}

	//BASIC VIEWS
	@Get("")
	@SecuredAction(read_only)
	public void view(HttpServerRequest request) {
		renderView(request);
		eventStore.createAndStoreEvent(ScrapbookEvent.ACCESS.name(), request);
	}

	@Get("/print")
	@SecuredAction(print)
	public void print(HttpServerRequest request) {
		renderView(request);
	}

	//////////////
	//// CRUD ////
	//////////////

	/**
	 * Creates a new blank scrapbook, relying on the title, the subtitle and the icon.
	 * @param request Incoming request
	 */
	@Post("")
	@SecuredAction(modify)
	public void createScrapbook(final HttpServerRequest request) {
		UserUtils.getUserInfos(eb, request, new Handler<UserInfos>() {
			public void handle(final UserInfos user) {
				if (user != null) {
					RequestUtils.bodyToJson(request, pathPrefix + "create", new Handler<JsonObject>() {
						public void handle(JsonObject data) {
							scrapbookService.createScrapbook(user, data, defaultResponseHandler(request));
						}
					});
				}
			}
		});
	}

	/**
	 * Returns the data associated with a scrapbook.
	 * @param request Incoming request containing the notebook id.
	 */
	@Get("/get/:id")
	@SecuredAction(value = view_ressource, type = ActionType.RESOURCE)
	public void getScrapbook(final HttpServerRequest request) {
		scrapbookService.getScrapbook(request.params().get("id"), defaultResponseHandler(request));
	}

	/**
	 * Lists every scrapbook associated with the user.
	 * @param request Incoming request
	 */
	@Get("/list/:folder")
	@SecuredAction(value = read_only, type = ActionType.AUTHENTICATED)
	public void listScrapbooks(final HttpServerRequest request) {
		final String folder = request.params().get("folder");
		UserUtils.getUserInfos(eb, request, new Handler<UserInfos>() {
			public void handle(final UserInfos user) {
				if (user != null && folder != null) {
					Handler<Either<String, JsonArray>> handler = arrayResponseHandler(request);
					scrapbookService.listScrapbooks(user, folder, handler);
				}
			}
		});
	}

	/**
	 * Updates a single scrapbook given its id, and new values for the title / thumbnail.
	 * @param request Incoming request
	 */
	@Put("/:id")
	@SecuredAction(value = contrib_ressource, type = ActionType.RESOURCE)
	public void updateScrapbook(final HttpServerRequest request) {
		RequestUtils.bodyToJson(request, pathPrefix + "update", new Handler<JsonObject>() {
			public void handle(JsonObject data) {
				scrapbookService.updateScrapbook(request.params().get("id"), data, defaultResponseHandler(request));
			}
		});
	}

	/**
	 * Deletes a single scrapbook based on its id.
	 * @param request Incoming request
	 */
	@Delete("/:id")
	@SecuredAction(value = manage_ressource, type = ActionType.RESOURCE)
	public void deleteScrapbook(final HttpServerRequest request) {
		scrapbookService.deleteScrapbook(request.params().get("id"), defaultResponseHandler(request));
	}

	///////////////////
	//// TRASH BIN ////
	///////////////////

	/**
	 * Puts a scrapbook into the trash bin.
	 * @param request Client request containing the id of the notebook.
	 */
	@Put("/:id/trash")
	@SecuredAction(value = manage_ressource, type = ActionType.RESOURCE)
	public void trashScrapbooks(final HttpServerRequest request) {
		final String id = request.params().get("id");
		scrapbookService.trashScrapbook(id, defaultResponseHandler(request));
	}

	/**
	 * Recovers a scrapbook from the trash bin.
	 * @param request Client request containing the id of the notebook.
	 */
	@Put("/:id/recover")
	@SecuredAction(value = manage_ressource, type = ActionType.RESOURCE)
	public void recoverScrapbook(final HttpServerRequest request) {
		final String id = request.params().get("id");
		scrapbookService.recoverScrapbook(id, defaultResponseHandler(request));
	}

	/////////////////
	//// SHARING ////
	/////////////////

	/**
	 * Lists sharing rights.
	 * @param request Client request containing the id of the notebook.
	 */
	@Get("/share/json/:id")
	@SecuredAction(value = view_ressource, type = ActionType.RESOURCE)
	public void listRights(final HttpServerRequest request) {
		super.shareJson(request, false);
	}

	/**
	 * Adds sharing rights.
	 * @param request Client request containing the id of the notebook.
	 */
	@Put("/share/json/:id")
	@SecuredAction(value = manage_ressource, type = ActionType.RESOURCE)
	public void addRights(final HttpServerRequest request) {
		UserUtils.getUserInfos(eb, request, new Handler<UserInfos>() {
			public void handle(UserInfos user) {
				if(user == null){
					badRequest(request);
					return;
				}

				JsonObject params = new JsonObject()
						.putString("uri", container.config().getString("host", "http://localhost:8090") +
								"/userbook/annuaire#" + user.getUserId() + "#" + user.getType())
						.putString("username", user.getUsername())
						.putString("resourceUri", container.config().getString("host", "http://localhost:8090") +
								pathPrefix + "#/view-scrapbook/" + request.params().get("id"));

				shareJsonSubmit(request, "scrapbook.share", false, params, null);
			}
		});
	}

	/**
	 * Drops sharing rights.
	 * @param request Client request containing the id of the notebook.
	 */
	@Put("/share/remove/:id")
	@SecuredAction(value = manage_ressource, type = ActionType.RESOURCE)
	public void dropRights(final HttpServerRequest request) {
		super.removeShare(request, false);
	}


}
