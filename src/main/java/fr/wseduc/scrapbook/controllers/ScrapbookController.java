package fr.wseduc.scrapbook.controllers;

import static org.entcore.common.http.response.DefaultResponseHandler.arrayResponseHandler;
import static org.entcore.common.http.response.DefaultResponseHandler.defaultResponseHandler;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import com.mongodb.QueryBuilder;
import fr.wseduc.mongodb.MongoDb;
import fr.wseduc.mongodb.MongoQueryBuilder;
import fr.wseduc.rs.*;
import fr.wseduc.scrapbook.Scrapbook;
import fr.wseduc.scrapbook.services.ScrapbookService;
import fr.wseduc.scrapbook.services.ScrapbookServiceMongoImpl;
import fr.wseduc.security.ActionType;
import fr.wseduc.security.SecuredAction;
import fr.wseduc.webutils.Either;
import fr.wseduc.webutils.request.RequestUtils;

import io.vertx.core.Vertx;
import org.entcore.common.appregistry.LibraryUtils;
import org.entcore.common.events.EventStore;
import org.entcore.common.events.EventStoreFactory;
import org.entcore.common.http.filter.OwnerOnly;
import org.entcore.common.http.filter.ResourceFilter;
import org.entcore.common.mongodb.MongoDbControllerHelper;
import org.entcore.common.user.UserInfos;
import org.entcore.common.user.UserUtils;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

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
		view_ressource		= "scrapbook.read",
		publish      		= "scrapbook.publish";

	public ScrapbookController(String collection, Vertx vertx) {
		super(collection);
		scrapbookService = new ScrapbookServiceMongoImpl(collection, vertx);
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
	 * Copy a given scrapbook
	 * @param request Incoming request
	 */
	@Post("/copy/:id")
	@SecuredAction(value = view_ressource, type = ActionType.RESOURCE)
	public void copyScrapbook(final HttpServerRequest request) {
		UserUtils.getUserInfos(eb, request, new Handler<UserInfos>() {
			public void handle(final UserInfos user) {
				if (user != null) {
					RequestUtils.bodyToJson(request, new Handler<JsonObject>() {
						public void handle(JsonObject data) {
							scrapbookService.copyScrapbook(user, data, defaultResponseHandler(request));
						}
					});
				}
				else
					unauthorized(request);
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
		final String scrapbookId = request.params().get("id");
		UserUtils.getUserInfos(eb, request, new Handler<UserInfos>() {
			public void handle(final UserInfos user) {
				if(user == null){
					badRequest(request);
					return;
				}

				RequestUtils.bodyToJson(request, pathPrefix + "update", new Handler<JsonObject>() {
					public void handle(final JsonObject data) {
						scrapbookService.getScrapbook(scrapbookId, new Handler<Either<String,JsonObject>>() {
							public void handle(Either<String, JsonObject> event) {
								if(event.isLeft()){
									defaultResponseHandler(request).handle(event);
									return;
								}

								final JsonObject scrapbook = event.right().getValue();
								final String ownerId = scrapbook.getJsonObject("owner" , new JsonObject()).getString("userId");
								final Boolean isOwner = user.getUserId().equals(ownerId);

								final Date lastUpdate = MongoDb.parseIsoDate(scrapbook.getJsonObject("modified",
										new JsonObject().put("$date", 0l)));

								final Calendar lastUpdateCal = Calendar.getInstance();
								lastUpdateCal.setTime(lastUpdate);

								final Calendar today = Calendar.getInstance();
								today.set(Calendar.HOUR_OF_DAY, 0);
								today.set(Calendar.MINUTE, 0);
								today.set(Calendar.SECOND, 0);
								today.set(Calendar.MILLISECOND, 0);

								final boolean doNotify = lastUpdateCal.before(today);

								scrapbookService.updateScrapbook(scrapbookId, data, new Handler<Either<String,JsonObject>>() {
									public void handle(Either<String, JsonObject> event) {
										if(event.isRight() && doNotify){
											JsonArray sharedArray = scrapbook.getJsonArray("shared", new JsonArray());

											final List<String> recipients = new ArrayList<>();
											//Notify the owner of the change
											if (ownerId != null && !isOwner) {
												recipients.add(ownerId);
											}
											final AtomicInteger remaining = new AtomicInteger(sharedArray.size());

											final JsonObject params = new JsonObject()
												.put("resourceUri", pathPrefix + "#/view-scrapbook/" + scrapbook.getString("_id", ""))
												.put("resourceName", scrapbook.getString("name", ""));

											final Handler<Void> finalHandler = new Handler<Void>() {
												public void handle(Void v) {
													if (remaining.decrementAndGet() < 1) {
														notification.notifyTimeline(
															request,
															"scrapbook.modified",
															user,
															recipients,
															scrapbook.getString("_id", ""),
															params);
													}
												}
											};

											for (Object j : sharedArray) {
												JsonObject json = (JsonObject) j;
												String userId = json.getString("userId");
												//Check if the contributor is causing the change (don't notify)
												if (userId != null && !user.getUserId().equals(userId)) {
													recipients.add(userId);
													finalHandler.handle(null);
												} else {
													String groupId = json.getString("groupId");
													if (groupId != null) {
														UserUtils.findUsersInProfilsGroups(groupId, eb, user.getUserId(), false, new Handler<JsonArray>() {
															@Override
															public void handle(JsonArray event) {
																if (event != null) {
																	for (Object o : event) {
																		if (!(o instanceof JsonObject)) continue;
																		JsonObject j = (JsonObject) o;
																		String id = j.getString("id");
																		recipients.add(id);
																	}
																}
																finalHandler.handle(null);
															}
														});
													} else {
														finalHandler.handle(null);
													}
												}
											}
										}

										defaultResponseHandler(request).handle(event);
									}
								});
							}
						});
					}
				});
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


	@Post("/:id/library")
	@SecuredAction(value = view_ressource, type = ActionType.RESOURCE)
	public void publishToLibrary(final HttpServerRequest request) {
		LibraryUtils.publish("ScrapBook", eb, request);
	}

	@Get("/library")
	@SecuredAction(publish)
	public void publish(final HttpServerRequest request) {
		// This route is used to create publish Workflow right, nothing to do
		return;
	}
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
						.put("uri", "/userbook/annuaire#" + user.getUserId() + "#" + user.getType())
						.put("username", user.getUsername())
						.put("resourceUri", pathPrefix + "#/view-scrapbook/" + request.params().get("id"));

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

	@Put("/share/resource/:id")
	@SecuredAction(value = manage_ressource, type = ActionType.RESOURCE)
	public void shareResource(final HttpServerRequest request) {
		UserUtils.getUserInfos(eb, request, new Handler<UserInfos>() {
			@Override
			public void handle(final UserInfos user) {
				if (user != null) {
					final String id = request.params().get("id");
					if(id == null || id.trim().isEmpty()) {
						badRequest(request, "invalid.id");
						return;
					}

					JsonObject params = new JsonObject()
							.put("uri", "/userbook/annuaire#" + user.getUserId() + "#" + user.getType())
							.put("username", user.getUsername())
							.put("resourceUri", pathPrefix + "#/view-scrapbook/" + request.params().get("id"));

					shareResource(request, "scrapbook.share", false, params, null);
				} else {
					unauthorized(request, "invalid.user");
				}
			}
		});
	}

	private void cleanFolders(String id, UserInfos user, List<String> recipientIds){
		//owner style keep the reference to the ressource
		JsonArray jsonRecipients = new JsonArray(recipientIds).add(user.getUserId());
		JsonObject query = MongoQueryBuilder.build(QueryBuilder.start("ressourceIds").is(id).and("owner.userId").notIn(jsonRecipients));
		JsonObject update = new JsonObject().put("$pull", new JsonObject().put("ressourceIds", new JsonObject().put("$nin",jsonRecipients)));
		mongo.update("scrapbookFolder", query, update, message -> {
			JsonObject body = message.body();
			if (!"ok".equals(body.getString("status"))) {
				String err = body.getString("error", body.getString("message", "unknown cleanFolder Error"));
				log.error("[cleanFolders] failed to clean folder because of: "+err);
			}
		});
	}

	public void doShareSucceed(HttpServerRequest request, String id, UserInfos user,JsonObject sharePayload, JsonObject result, boolean sendNotify){
		super.doShareSucceed(request, id, user, sharePayload, result, sendNotify);
		if(sharePayload!=null){
			Set<String> userIds = sharePayload.getJsonObject("users", new JsonObject()).getMap().keySet();
			Set<String> groupIds = sharePayload.getJsonObject("groups", new JsonObject()).getMap().keySet();
			UserUtils.getUserIdsForGroupIds(groupIds,user.getUserId(),this.eb, founded->{
				if(founded.succeeded()){
					List<String> userToKeep = new ArrayList<>(userIds);
					userToKeep.addAll(founded.result());
					cleanFolders(id, user, userToKeep);
				}else{
					log.error("[doShareSucceed] failed to found recipient because:",founded.cause());
				}
			});
		}
	}

}
