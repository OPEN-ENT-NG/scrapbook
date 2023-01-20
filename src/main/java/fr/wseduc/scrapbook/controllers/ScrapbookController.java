package fr.wseduc.scrapbook.controllers;

import com.fasterxml.jackson.core.type.TypeReference;
import com.mongodb.QueryBuilder;
import fr.wseduc.mongodb.MongoDb;
import fr.wseduc.mongodb.MongoQueryBuilder;
import fr.wseduc.rs.Delete;
import fr.wseduc.rs.Get;
import fr.wseduc.rs.Post;
import fr.wseduc.rs.Put;
import fr.wseduc.scrapbook.Scrapbook;
import fr.wseduc.scrapbook.services.ScrapbookService;
import fr.wseduc.scrapbook.to.*;
import fr.wseduc.security.ActionType;
import fr.wseduc.security.SecuredAction;
import fr.wseduc.webutils.Either;
import fr.wseduc.webutils.http.Renders;
import fr.wseduc.webutils.request.RequestUtils;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.vertx.core.Handler;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.entcore.common.events.EventHelper;
import org.entcore.common.events.EventStore;
import org.entcore.common.events.EventStoreFactory;
import org.entcore.common.mongodb.MongoDbControllerHelper;
import org.entcore.common.user.UserInfos;
import org.entcore.common.user.UserUtils;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static io.vertx.core.CompositeFuture.all;
import static org.entcore.common.http.response.DefaultResponseHandler.arrayResponseHandler;
import static org.entcore.common.http.response.DefaultResponseHandler.defaultResponseHandler;

public class ScrapbookController extends MongoDbControllerHelper {
	static final String RESOURCE_NAME = "scrapbook";
	//Computation service
	private final ScrapbookService scrapbookService;
	private EventHelper eventHelper;


	//Permissions
	public static final String
		read_only 			= "scrapbook.view",
		modify 				= "scrapbook.create",
		print				= "scrapbook.print",
		manage_ressource	= "scrapbook.manager",
		contrib_ressource	= "scrapbook.contrib",
		view_ressource		= "scrapbook.read",
		publish      		= "scrapbook.publish";

	public ScrapbookController(String collection, final ScrapbookService scrapbookService, Vertx vertx) {
		super(collection);
		this.scrapbookService = scrapbookService;
		final EventStore eventStore = EventStoreFactory.getFactory().getEventStore(Scrapbook.class.getSimpleName());
		this.eventHelper = new EventHelper(eventStore);
	}

	//BASIC VIEWS
	@Get("")
	@SecuredAction(read_only)
	public void view(HttpServerRequest request) {
		renderView(request);
		eventHelper.onAccess(request);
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
							final Handler<Either<String, JsonObject>> handler = defaultResponseHandler(request);
							scrapbookService.createScrapbook(user, data, eventHelper.onCreateResource(request, RESOURCE_NAME, handler));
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

								final Object modified = scrapbook.getValue("modified", 0l);
								final Date lastUpdate;
								if(modified instanceof Long) {
									lastUpdate = new Date((long)modified);
								} else {
									lastUpdate = MongoDb.parseIsoDate((JsonObject) modified);
								}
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

	/**
	 * Retrieves the ordered list of pages of a scrapbook.
	 * @param request Request param: id -> string whose value is the id of the scrapbook whose pages we want
	 */
	@Get("/:id/pages")
	@SecuredAction(value = view_ressource, type = ActionType.RESOURCE)
	public void searchPages(HttpServerRequest request) {
		final String scrapbookId = request.params().get("id");
		UserUtils.getAuthenticatedUserInfos(eb, request).onSuccess(userInfos -> {
			final ScrapbookPageSearchRequest searchRequest = new ScrapbookPageSearchRequest(
					scrapbookId,
					RequestUtils.getIntParam("fromIndex", request),
					RequestUtils.getIntParam("toIndex", request),
					RequestUtils.getListOfStringsParam("pages", request));
			scrapbookService.getPages(searchRequest, userInfos)
					.onSuccess(page -> Renders.render(request, page))
					.onFailure(th -> handleWellKnownErrorOrRenderUnknownError(th, request));
			eventHelper.onAccess(request);
		});
	}

	/**
	 * Saves the page order of the scrapbook.
	 * @param request
	 */
	@Post("/:id/pageOrder")
	@SecuredAction(value = contrib_ressource, type = ActionType.RESOURCE)
	public void savePageOrder(HttpServerRequest request) {
		final String scrapbookId = request.params().get("id");
		all(
			UserUtils.getAuthenticatedUserInfos(eb, request),
			RequestUtils.bodyToClass(request, new TypeReference<List<String>>(){})
		)
		.compose(userInfosAndBody -> {
			final List<String> pageOrder = userInfosAndBody.resultAt(1);
			return scrapbookService.savePageOrder(scrapbookId, pageOrder, userInfosAndBody.resultAt(0))
					.onSuccess(e -> Renders.render(request, new JsonObject().put("success", true), HttpResponseStatus.OK.code()))
					.onFailure(th -> renderError(request));
		});
	}

	/**
	 * Returns the details of a scrapbook page.
	 *
	 * Response body: {@see ScrapbookPageView}
	 * @param request
	 */
	@Get("/:id/pages/:scrapbookPageId")
	@SecuredAction(value = view_ressource, type = ActionType.RESOURCE)
	public void viewPage(HttpServerRequest request) {
		final String pageId = request.params().get("scrapbookPageId");
		UserUtils.getAuthenticatedUserInfos(eb, request).onSuccess(userInfos -> {
			scrapbookService.getPage(pageId, userInfos)
					.onSuccess(page -> Renders.render(request, page))
					.onFailure(th -> handleWellKnownErrorOrRenderUnknownError(th, request));
			eventHelper.onAccess(request);
		});
	}

	/**
	 * Delete a page of a scrapbook
	 *
	 * Response body: {@see ScrapbookDeletePageResponse}
	 * @param request
	 */
	@Delete("/:id/pages/:scrapbookPageId")
	@SecuredAction(value = contrib_ressource, type = ActionType.RESOURCE)
	public void deletePage(HttpServerRequest request) {
		final String scrapbookId = request.params().get("id");
		final String pageId = request.params().get("scrapbookPageId");
		UserUtils.getUserInfos(eb, request, userInfos -> {
			scrapbookService.deleteScrapbookPage(scrapbookId, pageId, userInfos)
					.onSuccess(response -> Renders.render(request, response))
					.onFailure(th -> handleWellKnownErrorOrRenderUnknownError(th, request));
			eventHelper.onAccess(request);
		});
	}

	/**
	 * Release the page lock that the caller obtained.
	 *
	 * Reponse body : {@see ScrapbookPageView} the released page (version and other fields may have changed).
	 *
	 * @param request
	 */
	@Post("/:id/pages/:scrapbookPageId/end-modification")
	@SecuredAction(value = contrib_ressource, type = ActionType.RESOURCE)
	public void endModification(HttpServerRequest request) {
		final String pageId = request.params().get("scrapbookPageId");
		UserUtils.getAuthenticatedUserInfos(eb, request).onSuccess(userInfos -> {
			scrapbookService.endModification(pageId, userInfos)
					.onSuccess(page -> Renders.render(request, page))
					.onFailure(th -> handleWellKnownErrorOrRenderUnknownError(th, request));
			eventHelper.onAccess(request);
		});
	}

	/**
	 * Notify the server that a scrapbook page is still in use by the user who locked it.
	 *
	 *
	 * @param request
	 */
	@Post("/:id/pages/:scrapbookPageId/keep-alive")
	@SecuredAction(value = contrib_ressource, type = ActionType.RESOURCE)
	public void keepAlive(HttpServerRequest request) {
		final String pageId = request.params().get("scrapbookPageId");
		UserUtils.getAuthenticatedUserInfos(eb, request).onSuccess(userInfos -> {
			scrapbookService.keepAlive(pageId, userInfos)
					.onSuccess(status -> {
						if(status.isSuccess()) {
							Renders.render(request, status);
						} else {
							final int code;
							if (ScrapbookService.ErrorCodes.LOCK_NOT_OWNED.getCode().equals(status.getError())) {
								code = HttpResponseStatus.UNAUTHORIZED.code();
							} else if (ScrapbookService.ErrorCodes.NOT_LOCKED.getCode().equals(status.getError())) {
								code = HttpResponseStatus.BAD_REQUEST.code();
							} else if (ScrapbookService.ErrorCodes.LOCK_GONE.getCode().equals(status.getError())) {
								code = HttpResponseStatus.GONE.code();
							} else {
								code = HttpResponseStatus.INTERNAL_SERVER_ERROR.code();
							}
							render(request, status, code);
						}
					})
					.onFailure(th -> handleWellKnownErrorOrRenderUnknownError(th, request));
			eventHelper.onAccess(request);
		});
	}

	/**
	 * Grant a lock to a user so the user can exclusively edit the page.
	 *
	 * @param request
	 */
	@Post("/:id/pages/:scrapbookPageId/start-modification")
	@SecuredAction(value = contrib_ressource, type = ActionType.RESOURCE)
	public void startPageModification(HttpServerRequest request) {
		all(
			UserUtils.getAuthenticatedUserInfos(eb, request),
			RequestUtils.bodyToClass(request, Long.class)
		)
		.onSuccess(userInfosAndBody -> {
			final AcquirePageLockRequest startModificationRequest = new AcquirePageLockRequest(
					request.params().get("id"),
					request.params().get("scrapbookPageId"),
					userInfosAndBody.resultAt(1));
			scrapbookService.startModification(startModificationRequest, userInfosAndBody.resultAt(0))
					.onSuccess(lockResponse -> {
						if(lockResponse.isSuccess()) {
							Renders.render(request, lockResponse);
						} else {
							final int code;
							final String errorCode = lockResponse.getError();
							final String errorMessage;
							if(ScrapbookService.ErrorCodes.WRONG_VERSION.getCode().equals(errorCode)) {
								code = HttpResponseStatus.BAD_REQUEST.code();
								errorMessage = "Please upgrade before locking";
							} else if(ScrapbookService.ErrorCodes.ALREADY_LOCKED.getCode().equals(errorCode)) {
								code = HttpResponseStatus.LOCKED.code();
								errorMessage = "Lock already owned by someone";
							} else {
								code = HttpResponseStatus.INTERNAL_SERVER_ERROR.code();
								errorMessage = "Internal server error";
							}
							// TODO change implementation
							renderError(request, JsonObject.mapFrom(lockResponse), code,  errorMessage);
						}
					})
					.onFailure(th -> handleWellKnownErrorOrRenderUnknownError(th, request));
			eventHelper.onAccess(request);
		});
	}

	/**
	 * Update a page if the caller owns a lock to the page.
	 * @param request
	 */
	@Put("/:id/pages/:scrapbookPageId")
	@SecuredAction(value = contrib_ressource, type = ActionType.RESOURCE)
	public void updatePage(HttpServerRequest request) {
		all(
				UserUtils.getAuthenticatedUserInfos(eb, request),
				RequestUtils.bodyToClass(request, ScrapbookPageUpdateRequest.class)
		)
		.onSuccess(userInfosAndBody -> {
			final String scrapbookId = request.params().get("id");
			final String scrapbookPageId = request.params().get("scrapbookPageId");
			scrapbookService.updatePage(scrapbookId, scrapbookPageId, userInfosAndBody.resultAt(1), userInfosAndBody.resultAt(0))
					.onSuccess(page -> {
						Renders.render(request, page);
					})
					.onFailure(th -> {
						final int code;
						final String errorCode = th.getMessage();
						final String errorMessage;
						if(ScrapbookService.ErrorCodes.WRONG_VERSION.name().equals(errorCode)) {
							code = HttpResponseStatus.BAD_REQUEST.code();
							errorMessage = "Please upgrade before locking";
						} else if(ScrapbookService.ErrorCodes.ALREADY_LOCKED.name().equals(errorCode)) {
							code = HttpResponseStatus.FORBIDDEN.code();
							errorMessage = "Lock already owned by someone";
						} else if (ScrapbookService.ErrorCodes.SCRAPBOOK_DELETED.getCode().equals(errorCode)) {
							code = HttpResponseStatus.GONE.code();
							errorMessage = errorCode;
						} else if (ScrapbookService.ErrorCodes.SCRAPBOOK_PAGE_NOT_FOUND.getCode().equals(errorCode)) {
							code = HttpResponseStatus.NOT_FOUND.code();
							errorMessage = errorCode;
						}  else {
							code = HttpResponseStatus.INTERNAL_SERVER_ERROR.code();
							errorMessage = "Internal server error";
						}
						renderError(request, new JsonObject().put("message", errorMessage), code,  errorMessage);
					});
			eventHelper.onAccess(request);
		});
	}

	/**
	 * Creates a new page for the scrapbook at the specified position (or at the end if no position is specified).
	 * @param request
	 */
	@Post("/:id/pages")
	@SecuredAction(value = contrib_ressource, type = ActionType.RESOURCE)
	public void createPage(HttpServerRequest request) {
		final String scrapbookId = request.params().get("id");
		all(
			UserUtils.getAuthenticatedUserInfos(eb, request),
			RequestUtils.bodyToClass(request, ScrapbookPageCreationMetadata.class)
		)
		.compose(userInfosAndBody -> {
			final ScrapbookPageCreationMetadata metadata = userInfosAndBody.resultAt(1);
			final ScrapbookPageCreationRequest creationRequest = new ScrapbookPageCreationRequest(scrapbookId, metadata);
			return scrapbookService.createPage(creationRequest, userInfosAndBody.resultAt(0))
					.onSuccess(e -> Renders.render(request, e, HttpResponseStatus.CREATED.code()))
					.onFailure(th -> handleWellKnownErrorOrRenderUnknownError(th, request));
		});
	}

	private void handleWellKnownErrorOrRenderUnknownError(final Throwable th, final HttpServerRequest request) {
		final String errorCode = th.getMessage();
		if(errorCode == null) {
			renderError(request);
		} else {
			final JsonObject body = new JsonObject().put("success", false);
			if (ScrapbookService.ErrorCodes.SCRAPBOOK_DELETED.getCode().equals(errorCode)) {
				render(request, body.put("error", errorCode), HttpResponseStatus.GONE.code());
			} else if (ScrapbookService.ErrorCodes.SCRAPBOOK_PAGE_NOT_FOUND.getCode().equals(errorCode)) {
				render(request, body.put("error", errorCode), HttpResponseStatus.NOT_FOUND.code());
			} else {
				renderError(request);
			}
		}
	}

}
