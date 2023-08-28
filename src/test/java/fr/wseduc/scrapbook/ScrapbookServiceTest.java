package fr.wseduc.scrapbook;

import fr.wseduc.scrapbook.services.ScrapbookMetricsRecorderFactory;
import fr.wseduc.scrapbook.services.ScrapbookService;
import fr.wseduc.scrapbook.services.impl.ScrapbookServiceMongoImpl;
import fr.wseduc.scrapbook.to.*;
import io.vertx.core.CompositeFuture;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.json.Json;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.core.logging.Logger;
import io.vertx.core.logging.LoggerFactory;
import io.vertx.ext.unit.TestContext;
import io.vertx.ext.unit.junit.VertxUnitRunner;
import org.apache.commons.lang3.tuple.Pair;
import org.entcore.common.events.EventStoreFactory;
import org.entcore.common.notification.TimelineHelper;
import org.entcore.common.user.UserInfos;
import org.entcore.test.TestHelper;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.testcontainers.containers.MongoDBContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

import static java.lang.System.currentTimeMillis;

@RunWith(VertxUnitRunner.class)
public class ScrapbookServiceTest {
    private static Logger log = LoggerFactory.getLogger(ScrapbookServiceTest.class);
    private static final Random random = new Random();
    private static final String[] colors = new String[]{null, "black", "green", "blue", "purple"};
    private static ScrapbookService scrapbookService;
    protected static final TestHelper test = TestHelper.helper();
    @ClassRule
    public static MongoDBContainer mongoDBContainer = test.database().createMongoContainer().withReuse(true);
    private boolean force = false;
    
    @BeforeClass
    public static void setUp(final TestContext context) throws Exception {
        EventStoreFactory.getFactory().setVertx(test.vertx());
        ScrapbookMetricsRecorderFactory.init(test.vertx(), new JsonObject());
        test.database().initMongo(context, mongoDBContainer);
        final JsonObject serviceConfiguration = new JsonObject();
        scrapbookService = new ScrapbookServiceMongoImpl(serviceConfiguration, test.vertx(), "", new TimelineHelper(test.vertx(), test.vertx().eventBus(), new JsonObject()));
    }

    /**
     * <u>GOAL</u> : Scrapbook pages can be created, inserted and retrieved.
     *
     * <u>STEPS</u> :
     * <ol>
     *     <li>Create a scrapbook</li>
     *     <li>Create a page</li>
     *     <li>verify that the created page can be retrieved and has the expected values</li>
     *     <li>Create a new page at index 1</li>
     *     <li>verify that the created page has been inserted at the end of the page list and has the expected values</li>
     *     <li>Create a new page at index 1</li>
     *     <li>verify that the created page has been inserted at the index 1 and that it has the expected values</li>
     *     <li>Create a new page without specifying the index</li>
     *     <li>verify that the created page has been added at the end of the page list</li>
     *     <li>verify that the field pageOrder of the scrapbook is correct</li>
     *     <li>verify that the pages fetched via the route /scrapbook/:id/pages are well ordered</li>
     * </ol>
     *
     * @param context Test context
     */
    @Test
    public void testCreatePages(final TestContext context) {
        final List<ScrapbookPageCreationRequest> pagesCreationRequest = new ArrayList<>();
        final List<ScrapbookPageView> createdPages = new ArrayList<>();
        final UserInfos user = test.directory().generateUser("contributor1");
        final StringBuilder scrapbookId = new StringBuilder();
        createScrapbook(user, "testCreatePage", "subTitle")
                .compose(id -> {
                    scrapbookId.append(id);
                    return createRandomPage(1, scrapbookId, pagesCreationRequest, createdPages, user);
                })
                .compose(createdPage -> assertCreatePageMatchCreationRequest(1, pagesCreationRequest, createdPage, user, 1, context))
                .compose(pages -> createRandomPage(2, scrapbookId, pagesCreationRequest, createdPages, user))
                .compose(createdPage -> assertCreatePageMatchCreationRequest(2, pagesCreationRequest, createdPage, user, 2, context))
                .compose(pages -> createRandomPage(2, scrapbookId, pagesCreationRequest, createdPages, user))
                .compose(createdPage -> assertCreatePageMatchCreationRequest(2, pagesCreationRequest, createdPage, user, 3, context))
                .compose(pages -> createRandomPage(null, scrapbookId, pagesCreationRequest, createdPages, user))
                .compose(createdPage -> assertCreatePageMatchCreationRequest(4, pagesCreationRequest, createdPage, user, 4, context))
                .compose(e -> scrapbookService.getPages(new ScrapbookPageSearchRequest(scrapbookId.toString(), null, null, null), user))
                .compose(pages -> {
                    final List<String> expectedOrderedPageIds = new ArrayList<>();
                    for (int i = 0; i < pages.size(); i++) {
                        assertSameScrapbookData(pagesCreationRequest.get(i), pages.get(i), context, "The pages fetched via /pages do not match the ones we are supposed to have");
                        expectedOrderedPageIds.add(pages.get(i).getId());
                    }
                    final Promise<Void> promise = Promise.promise();
                    scrapbookService.getScrapbook(scrapbookId.toString(), event -> {
                        context.assertFalse(event.isLeft(), "could not fetch scrapbook");
                        final JsonArray pageOrder = event.right().getValue().getJsonArray("pageOrder");
                        final List<String> pageIds = pageOrder.stream().map(e -> (String) e).collect(Collectors.toList());
                        context.assertEquals(expectedOrderedPageIds, pageIds, "The overall order of the pages is not right");
                        promise.complete();
                    });
                    return promise.future();
                })
                .onComplete(context.asyncAssertSuccess());
    }

    /**
     * <u>GOAL</u> : Page needs locking to be updated
     *
     * <u>STEPS</u> :
     * <ol>
     *     <li>Create a scrapbook</li>
     *     <li>Create a page</li>
     *     <li>Update the page</li>
     *     <li>verify that the update is refused because of a lock not owned error</li>
     * </ol>
     *
     * @param context Test context
     */
    @Test
    public void testUpdaterNeedsALock(final TestContext context) {
        final List<ScrapbookPageCreationRequest> pagesCreationRequest = new ArrayList<>();
        final List<ScrapbookPageView> createdPages = new ArrayList<>();
        final UserInfos user = test.directory().generateUser("contributorA");
        final StringBuilder scrapbookId = new StringBuilder();
        final String tabId = "ID";
        final ScrapbookService.UserTabinfos userTabInfos = new ScrapbookService.UserTabinfos(user, tabId, force);
        createScrapbook(user, "testNeedToLockBeforeEditing", "subTitle")
                .compose(id -> {
                    scrapbookId.append(id);
                    return createRandomPage(1, scrapbookId, pagesCreationRequest, createdPages, user);
                })
                .compose(createdPage -> {
                    final ScrapbookPageUpdateRequest updateRequest = new ScrapbookPageUpdateRequest(
                            createRandomLayers(), "coucou", "tata", 0
                    );
                    return scrapbookService.updatePage(scrapbookId.toString(), createdPage.getId(), updateRequest, userTabInfos, null);
                })
                .onSuccess(updateResponse -> {
                    context.assertFalse(updateResponse.isSuccess(), "Page update should have been blocked because it requires locking");
                    context.assertEquals(updateResponse.getMessage(), ScrapbookService.ErrorCodes.LOCK_NOT_OWNED.getCode(), "Update response should mentiong the fact that the page requries locking");
                })
                .onComplete(context.asyncAssertSuccess());
    }

    /**
     * <u>GOAL</u> : Page can be updated after getting a lock on it.
     *
     * <u>STEPS</u> :
     * <ol>
     *     <li>Create a scrapbook</li>
     *     <li>Create a page</li>
     *     <li>Get a lock on the page</li>
     *     <li>Update the page</li>
     *     <li>verify that the page was successfully updated</li>
     * </ol>
     *
     * @param context Test context
     */
    @Test
    public void testUpdateAfterGettingLock(final TestContext context) {
        final List<ScrapbookPageCreationRequest> pagesCreationRequest = new ArrayList<>();
        final List<ScrapbookPageView> createdPages = new ArrayList<>();
        final UserInfos user = test.directory().generateUser("contributorB");
        final StringBuilder scrapbookId = new StringBuilder();
        final String tabId = "ID";
        final ScrapbookService.UserTabinfos userTabInfos = new ScrapbookService.UserTabinfos(user, tabId, force);
        final ScrapbookPageUpdateRequest updateRequest = new ScrapbookPageUpdateRequest(
                createRandomLayers(), "coucou", "tata", 0
        );
        createScrapbook(user, "testNeedToLockBeforeEditing", "subTitle")
                .compose(id -> {
                    scrapbookId.append(id);
                    return createRandomPage(1, scrapbookId, pagesCreationRequest, createdPages, user);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId.toString(), createdPage.getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfos);
                })
                .map(lockedResponse -> {
                    context.assertTrue(lockedResponse.isSuccess())
                            .assertEquals(1, lockedResponse.getPage().getVersion())
                            .assertNotNull(lockedResponse.getPage().getLock())
                            .assertEquals(user.getUserId(), lockedResponse.getPage().getLock().getOwnerId());
                    return lockedResponse.getPage();
                })
                .compose(createdPage -> scrapbookService.updatePage(scrapbookId.toString(), createdPage.getId(), updateRequestForVersion(updateRequest, 1), userTabInfos, null))
                .map(updateResponse -> {
                    context.assertTrue(updateResponse.isSuccess(), "Page update should have succeeded because the user got a lock");
                    context.assertEquals(2, updateResponse.getPage().getVersion());
                    context.assertNotNull(updateResponse.getPage().getLock());
                    context.assertEquals(user.getUserId(), updateResponse.getPage().getLock().getOwnerId());
                    return updateResponse;
                })
                .compose(createdPage -> scrapbookService.endModification(createdPage.getPage().getId(), new ScrapbookService.UserTabinfos(user, tabId, force)))
                .map(endLockedPage -> {
                    context.assertEquals(3, endLockedPage.getVersion());
                    return endLockedPage;
                })
                .compose(page -> scrapbookService.getPage(page.getId(), user))
                .onSuccess(page -> {
                    context.assertEquals(3, page.getVersion())
                            .assertNull(page.getLock());
                    assertSameScrapbookData(updateRequest, page, context);
                })
                .onComplete(context.asyncAssertSuccess());
    }

    /**
     * <u>GOAL</u> : Page can be updated after getting a lock on it only if the specified version is the right one.
     *
     * <u>STEPS</u> :
     * <ol>
     *     <li>Create a scrapbook</li>
     *     <li>Create a page</li>
     *     <li>Get a lock on the page</li>
     *     <li>Update the page with the correct version</li>
     *     <li>verify that the page was successfully updated</li>
     *     <li>Update the page with an incorrect version</li>
     *     <li>verify that an explicit error is returned</li>
     *     <li>Update the page with a correct version</li>
     *     <li>verify that the page was successfully updated</li>
     * </ol>
     *
     * @param context Test context
     */
    @Test
    public void testUpdateFailsIfTheVersionIsNotOkay(final TestContext context) {
        final List<ScrapbookPageCreationRequest> pagesCreationRequest = new ArrayList<>();
        final List<ScrapbookPageView> createdPages = new ArrayList<>();
        final UserInfos user = test.directory().generateUser("contributorB");
        final StringBuilder scrapbookId = new StringBuilder();
        final String tabId = "ID";
        final ScrapbookPageUpdateRequest updateRequest = new ScrapbookPageUpdateRequest(
                createRandomLayers(), "coucou", "tata", 0
        );
        final ScrapbookService.UserTabinfos userTabInfos = new ScrapbookService.UserTabinfos(user, tabId, force);
        createScrapbook(user, "testNeedToLockBeforeEditing", "subTitle")
                .compose(id -> {
                    scrapbookId.append(id);
                    return createRandomPage(1, scrapbookId, pagesCreationRequest, createdPages, user);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId.toString(), createdPage.getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfos);
                })
                .map(lockedResponse -> {
                    context.assertTrue(lockedResponse.isSuccess())
                            .assertEquals(1, lockedResponse.getPage().getVersion())
                            .assertNotNull(lockedResponse.getPage().getLock())
                            .assertEquals(user.getUserId(), lockedResponse.getPage().getLock().getOwnerId());
                    return lockedResponse.getPage();
                })
                // Update OK with good version
                .compose(createdPage -> scrapbookService.updatePage(scrapbookId.toString(), createdPage.getId(), updateRequestForVersion(updateRequest, 1), userTabInfos, null))
                .map(updateResponse -> {
                    context.assertTrue(updateResponse.isSuccess(), "Page update should have succeeded because the user got a lock");
                    context.assertEquals(2, updateResponse.getPage().getVersion());
                    context.assertNotNull(updateResponse.getPage().getLock());
                    context.assertEquals(user.getUserId(), updateResponse.getPage().getLock().getOwnerId());
                    return updateResponse;
                })
                // Update KO with bad version
                .compose(createdPage -> {
                    return scrapbookService.updatePage(scrapbookId.toString(), createdPage.getPage().getId(), updateRequestForVersion(updateRequest, 1), userTabInfos, null);
                })
                .onComplete(asyncResult -> {
                    context.assertTrue(asyncResult.succeeded(), "Page update should have failed because the version is not the one");
                    context.assertEquals(ScrapbookService.ErrorCodes.WRONG_VERSION.getCode(), asyncResult.result().getMessage());
                })
                // Update OK with good version
                .compose(createdPage -> scrapbookService.updatePage(scrapbookId.toString(), createdPages.get(0).getId(), updateRequestForVersion(updateRequest, 2), userTabInfos, null))
                .map(updateResponse -> {
                    context.assertTrue(updateResponse.isSuccess(), "Page update should have succeeded because the user got a lock");
                    context.assertEquals(3, updateResponse.getPage().getVersion());
                    context.assertNotNull(updateResponse.getPage().getLock());
                    context.assertEquals(user.getUserId(), updateResponse.getPage().getLock().getOwnerId());
                    return updateResponse;
                })
                .compose(createdPage -> scrapbookService.endModification(createdPage.getPage().getId(), new ScrapbookService.UserTabinfos(user, tabId, force)))
                .map(endLockedPage -> {
                    context.assertEquals(4, endLockedPage.getVersion());
                    return endLockedPage;
                })
                .compose(page -> scrapbookService.getPage(page.getId(), user))
                .onSuccess(page -> {
                    context.assertEquals(4, page.getVersion())
                            .assertNull(page.getLock());
                    assertSameScrapbookData(updateRequest, page, context);
                })
                .onComplete(context.asyncAssertSuccess());
    }


    /**
     * <u>GOAL</u> : Page cannot be updated by a user who does not have a lock on it.
     *
     * <u>STEPS</u> :
     * <ol>
     *     <li>Create user A and user B</li>
     *     <li>A creates a scrapbook</li>
     *     <li>A creates two pages and keep the locks on each page</li>
     *     <li>B tries to start modifying a page</li>
     *     <li>verify that the request is denied</li>
     *     <li>B tries to update a page</li>
     *     <li>verify that the request is denied</li>
     *     <li>B tries to end modifying a page</li>
     *     <li>verify that the request is denied</li>
     *     <li>A releases page 2</li>
     *     <li>B tries to start modifying a page</li>
     *     <li>verify that the request is accepted and the version of the page is incremented</li>
     *     <li>B tries to update a page</li>
     *     <li>verify that the request is accepted and the page is updated</li>
     *     <li>B tries to end modifying a page</li>
     *     <li>verify that the request is accepted and the version of the page is incremented</li>
     *     <li>B tries to update a page</li>
     *     <li>verify that the request is denied</li>
     * </ol>
     *
     * @param context Test context
     */
    @Test
    public void testPageLockPreventUpdatingAPage(final TestContext context) {
        final UserInfos userA = test.directory().generateUser("contributorLockA");
        final UserInfos userB = test.directory().generateUser("contributorLockB");
        final List<ScrapbookPageCreationRequest> pagesCreationRequest = new ArrayList<>();
        final List<ScrapbookPageView> createdPages = new ArrayList<>();
        final StringBuilder scrapbookId = new StringBuilder();
        final String tabId = "ID";
        final ScrapbookService.UserTabinfos userTabInfosA = new ScrapbookService.UserTabinfos(userA, tabId, force);
        final ScrapbookService.UserTabinfos userTabInfosB = new ScrapbookService.UserTabinfos(userB, tabId, force);
        final ScrapbookPageUpdateRequest updateRequest = new ScrapbookPageUpdateRequest(
                createRandomLayers(), "coucou", "tata", 0
        );
        createScrapbook(userA, "testPageLockPreventUpdatingAPage", "subTitle")
                .onSuccess(id -> scrapbookId.append(id))
                .compose(e -> createRandomPage(1, scrapbookId, pagesCreationRequest, createdPages, userA))
                .compose(id -> createRandomPage(2, scrapbookId, pagesCreationRequest, createdPages, userA))
                // User A locks both pages
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId.toString(), createdPages.get(0).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId.toString(), createdPages.get(1).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                // User B tries to get a lock on page 1
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId.toString(), createdPages.get(0).getId(), 1);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB);
                })
                .onSuccess(modificationResponse -> context
                        .assertFalse(modificationResponse.isSuccess(), "User B should not be able to start modifying a page not owned")
                        .assertEquals(userA.getUserId(), modificationResponse.getPage().getLock().getOwnerId())
                        .assertEquals(ScrapbookService.ErrorCodes.ALREADY_LOCKED.getCode(), modificationResponse.getError()))

                // User B tries to update page 1
                .compose(createdPage -> scrapbookService.updatePage(scrapbookId.toString(), createdPages.get(0).getId(), updateRequest, userTabInfosB, null).map(createdPage)
                        .onSuccess(e -> context.fail("User B should not be able to update page"))
                        .otherwise(th -> {
                            context.assertEquals(ScrapbookService.ErrorCodes.LOCK_NOT_OWNED.getCode(), th.getMessage(), "User B should see an error telling that the page is already locked");
                            return createdPage;
                        })
                )
                // User B tries to release lock of page 1
                .compose(createdPage -> scrapbookService.endModification(createdPage.getPage().getId(), new ScrapbookService.UserTabinfos(userB, tabId, force)).mapEmpty()
                        .onSuccess(e -> context.fail("User B should not be able to release lock of page 1"))
                        .otherwise(th -> {
                            context.assertEquals(ScrapbookService.ErrorCodes.LOCK_NOT_OWNED.getCode(), th.getMessage(), "User B should see an error telling that the page is already locked");
                            return null;
                        })
                )
                // User A releases lock of page 1
                .compose(createdPage -> scrapbookService.endModification(createdPages.get(0).getId(), new ScrapbookService.UserTabinfos(userA, tabId, force)))
                .onSuccess(releasedPage -> {
                    context.assertEquals(2, releasedPage.getVersion(), "Version should have been incremented")
                            .assertNull(releasedPage.getLock());
                })
                // User B tries to get a lock on page 1
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId.toString(), createdPages.get(0).getId(), 2);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB);
                })
                .onSuccess(modificationResponse -> context
                        .assertTrue(modificationResponse.isSuccess(), "User B should not be able to start modifying a page not owned")
                        .assertEquals(3, modificationResponse.getPage().getVersion()))
                // User B tries to update page 1
                .compose(createdPage -> scrapbookService.updatePage(scrapbookId.toString(), createdPages.get(0).getId(), updateRequestForVersion(updateRequest, createdPage.getPage().getVersion()), userTabInfosB, null))
                .onSuccess(e -> context.assertEquals(4, e.getPage().getVersion(), "User B update should have incremented the version"))
                // User B tries to release lock of page 1
                .onSuccess(createdPage -> scrapbookService.endModification(createdPage.getPage().getId(), new ScrapbookService.UserTabinfos(userB, tabId, force)))
                .onSuccess(e -> context.assertEquals(4, e.getPage().getVersion(), "User B lock release should not have incremented the version"))
                .onComplete(context.asyncAssertSuccess());
    }


    /**
     * <u>GOAL</u> : Page cannot be updated by a user who does not have a lock on it.
     *
     * <u>STEPS</u> :
     * <ol>
     *     <li>Create user A and user B</li>
     *     <li>A creates 2 scrapbooks with 3 pages each</li>
     *     <li>A locks the first 2 pages of scrapbook 1 and the last page of scrapbook 2</li>
     *     <li>B locks the last page of scrapbook 1 and the first 2 pages of scrapbook 2</li>
     *     <li>B tries to start modifying a page owned by A</li>
     *     <li>verify that the request is denied</li>
     *     <li>A tries to start modifying a page owned by B</li>
     *     <li>verify that the request is denied</li>
     *     <li>A releases all her locks on scrapbook 1 but keeps her locks on scrapbook 2</li>
     *
     *     <li>B tries to start modifying page 1 of scrapbook 1</li>
     *     <li>verify that the request is accepted and the version of the page is incremented</li>
     *     <li>B tries to start modifying page 2 of scrapbook 1</li>
     *     <li>verify that the request is accepted and the version of the page is incremented</li>
     *     <li>B tries to start modifying page 3 of scrapbook 2</li>
     *     <li>verify that the request is denied</li>
     *
     *     <li>A tries to start modifying page 3 of scrapbook 1</li>
     *     <li>verify that the request is denied</li>
     *     <li>A tries to update page 1 of scrapbook 1</li>
     *     <li>verify that the request is denied because the page is not locked</li>
     *     <li>A tries to update page 2 of scrapbook 1</li>
     *     <li>verify that the request is denied because the page is not locked</li>
     * </ol>
     *
     * @param context Test context
     */
    @Test
    public void testPageLocksCanBeReleasedAllAtOnce(final TestContext context) {
        final UserInfos userA = test.directory().generateUser("contributorLockA");
        final UserInfos userB = test.directory().generateUser("contributorLockB");
        final List<ScrapbookPageCreationRequest> pagesCreationRequest1 = new ArrayList<>();
        final List<ScrapbookPageCreationRequest> pagesCreationRequest2 = new ArrayList<>();
        final List<ScrapbookPageView> createdPages1 = new ArrayList<>();
        final List<ScrapbookPageView> createdPages2 = new ArrayList<>();
        final StringBuilder scrapbookId1 = new StringBuilder();
        final StringBuilder scrapbookId2 = new StringBuilder();
        final String tabId = "ID";
        final ScrapbookPageUpdateRequest updateRequest = new ScrapbookPageUpdateRequest(
                createRandomLayers(), "coucou", "tata", 0
        );
        final ScrapbookService.UserTabinfos userTabInfosA = new ScrapbookService.UserTabinfos(userA, tabId, force);
        final ScrapbookService.UserTabinfos userTabInfosB = new ScrapbookService.UserTabinfos(userB, tabId, force);
        // Create scrapbook 1
        createScrapbook(userA, "testPageLockPreventUpdatingAPage1", "subTitle")
                .onSuccess(scrapbookId1::append)
                .compose(e -> createRandomPage(1, scrapbookId1, pagesCreationRequest1, createdPages1, userA))
                .compose(id -> createRandomPage(2, scrapbookId1, pagesCreationRequest1, createdPages1, userA))
                .compose(id -> createRandomPage(3, scrapbookId1, pagesCreationRequest1, createdPages1, userA))
                // Create scrapbook 2
                .compose(e -> createScrapbook(userA, "testPageLockPreventUpdatingAPage2", "subTitle"))
                .onSuccess(scrapbookId2::append)
                .compose(e -> createRandomPage(1, scrapbookId2, pagesCreationRequest2, createdPages2, userA))
                .compose(id -> createRandomPage(2, scrapbookId2, pagesCreationRequest2, createdPages2, userA))
                .compose(id -> createRandomPage(3, scrapbookId2, pagesCreationRequest2, createdPages2, userA))
                // User A locks the first 2 pages of scrapbook 1 and the last page of scrapbook 2
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId1.toString(), createdPages1.get(0).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId1.toString(), createdPages1.get(1).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(2).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                // User B locks the last page of scrapbook 1 and the first 2 pages of scrapbook 2
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId1.toString(), createdPages1.get(2).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(0).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(1).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(2).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                // User B tries to start modifying a page owned by A
                .compose(createdPage -> {
                    final List<Pair<String, String>> pageIdentifications = new ArrayList<>();
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(0).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(1).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId2.toString(), createdPages2.get(2).getId()));
                    final Promise<Void> promise = Promise.promise();
                    final List<Future> futures = pageIdentifications.stream()
                            .map(pi -> new AcquirePageLockRequest(pi.getKey(), pi.getValue(), 1))
                            .map(req -> scrapbookService.startModification(req, userTabInfosB))
                            .collect(Collectors.toList());
                    CompositeFuture.join(futures).onComplete(e -> {
                        if (e.succeeded()) {
                            context.assertTrue(futures.stream()
                                            .map(f -> (StartScrapbookPageModificationResponse) f.result())
                                            .map(StartScrapbookPageModificationResponse::getError)
                                            .allMatch(error -> ScrapbookService.ErrorCodes.ALREADY_LOCKED.getCode().equals(error)),
                                    "Should not have been able to lock any page"
                            );
                        }
                        promise.complete();
                    });
                    return promise.future();
                })
                // User A tries to start modifying a page owned by B
                .compose(createdPage -> {
                    final List<Pair<String, String>> pageIdentifications = new ArrayList<>();
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(2).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId2.toString(), createdPages2.get(0).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId2.toString(), createdPages2.get(1).getId()));
                    final Promise<Void> promise = Promise.promise();
                    final List<Future> futures = pageIdentifications.stream()
                            .map(pi -> new AcquirePageLockRequest(pi.getKey(), pi.getValue(), 1))
                            .map(req -> scrapbookService.startModification(req, userTabInfosA))
                            .collect(Collectors.toList());
                    CompositeFuture.join(futures).onComplete(e -> {
                        if (e.succeeded()) {
                            context.assertTrue(futures.stream()
                                            .map(f -> (StartScrapbookPageModificationResponse) f.result())
                                            .map(StartScrapbookPageModificationResponse::getError)
                                            .allMatch(error -> ScrapbookService.ErrorCodes.ALREADY_LOCKED.getCode().equals(error)),
                                    "Should not have been able to lock any page"
                            );
                        }
                        promise.complete();
                    });
                    return promise.future();
                })
                // User A releases all her locks on scrapbook 1
                .compose(createdPage -> scrapbookService.releaseLocks(scrapbookId1.toString(), new ScrapbookService.UserTabinfos(userA, tabId, force)))
                // User B tries to start modifying a page previously owned by A
                .compose(createdPage -> {
                    final List<Pair<String, String>> pageIdentifications = new ArrayList<>();
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(0).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(1).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId2.toString(), createdPages2.get(2).getId()));
                    final Promise<Void> promise = Promise.promise();
                    final List<Future> futures = pageIdentifications.stream()
                            .map(pi -> new AcquirePageLockRequest(pi.getKey(), pi.getValue(), 1))
                            .map(req -> scrapbookService.startModification(req, userTabInfosB))
                            .collect(Collectors.toList());
                    CompositeFuture.join(futures).onComplete(e -> {
                        if (e.succeeded()) {
                            promise.complete();
                        } else {
                            promise.fail("Should have been able to lock all the pages on scrapbook 1");
                        }
                    });
                    return promise.future();
                })
                // User B tries to modify a page still owned by A
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(2).getId(), 1);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB);
                })
                // User A can update a page he still owns on a different scrapbook
                .compose(createdPage -> scrapbookService.updatePage(scrapbookId2.toString(), createdPages2.get(2).getId(), updateRequest, userTabInfosA, null))
                .onComplete(context.asyncAssertSuccess());
    }

    /**
     * <u>GOAL</u> : Page cannot be updated by a tab who does not have a lock on it (for the same user)
     *
     * <u>STEPS</u> :
     * <ol>
     *     <li>Create user with 2 tabs: tabA & tabB</li>
     *     <li>tabA creates 2 scrapbooks with 3 pages each</li>
     *     <li>tabA locks the first 2 pages of scrapbook 1 and the last page of scrapbook 2</li>
     *     <li>tabB locks the last page of scrapbook 1 and the first 2 pages of scrapbook 2</li>
     *     <li>tabB tries to start modifying a page owned by tabA</li>
     *     <li>verify that the request is denied</li>
     *     <li>tabA tries to start modifying a page owned by tabB</li>
     *     <li>verify that the request is denied</li>
     *     <li>tabA releases all her locks on scrapbook 1 but keeps her locks on scrapbook 2</li>
     *
     *     <li>tabB tries to start modifying page 1 of scrapbook 1</li>
     *     <li>verify that the request is accepted and the version of the page is incremented</li>
     *     <li>tabB tries to start modifying page 2 of scrapbook 1</li>
     *     <li>verify that the request is accepted and the version of the page is incremented</li>
     *     <li>tabB tries to start modifying page 3 of scrapbook 2</li>
     *     <li>verify that the request is denied</li>
     *     <li>tabB tries to start modifying page 3 of scrapbook 2 with force flag</li>
     *     <li>verify that the request is accepted</li>
     *
     * </ol>
     *
     * @param context Test context
     */
    @Test
    public void testPageLocksByTabs(final TestContext context) {
        final UserInfos user = test.directory().generateUser("contributorLockByTab");
        final List<ScrapbookPageCreationRequest> pagesCreationRequest1 = new ArrayList<>();
        final List<ScrapbookPageCreationRequest> pagesCreationRequest2 = new ArrayList<>();
        final List<ScrapbookPageView> createdPages1 = new ArrayList<>();
        final List<ScrapbookPageView> createdPages2 = new ArrayList<>();
        final StringBuilder scrapbookId1 = new StringBuilder();
        final StringBuilder scrapbookId2 = new StringBuilder();
        final String tabIdA = "TAB_A";
        final String tabIdB = "TAB_B";
        final ScrapbookPageUpdateRequest updateRequest = new ScrapbookPageUpdateRequest(
                createRandomLayers(), "coucou", "tata", 0
        );
        final ScrapbookService.UserTabinfos userTabInfosA = new ScrapbookService.UserTabinfos(user, tabIdA, force);
        final ScrapbookService.UserTabinfos userTabInfosB = new ScrapbookService.UserTabinfos(user, tabIdB, force);
        // Create scrapbook 1
        createScrapbook(user, "testPageLockPreventUpdatingAPage1", "subTitle")
                .onSuccess(scrapbookId1::append)
                .compose(e -> createRandomPage(1, scrapbookId1, pagesCreationRequest1, createdPages1, user))
                .compose(id -> createRandomPage(2, scrapbookId1, pagesCreationRequest1, createdPages1, user))
                .compose(id -> createRandomPage(3, scrapbookId1, pagesCreationRequest1, createdPages1, user))
                // Create scrapbook 2
                .compose(e -> createScrapbook(user, "testPageLockPreventUpdatingAPage2", "subTitle"))
                .onSuccess(scrapbookId2::append)
                .compose(e -> createRandomPage(1, scrapbookId2, pagesCreationRequest2, createdPages2, user))
                .compose(id -> createRandomPage(2, scrapbookId2, pagesCreationRequest2, createdPages2, user))
                .compose(id -> createRandomPage(3, scrapbookId2, pagesCreationRequest2, createdPages2, user))
                // TAB A locks the first 2 pages of scrapbook 1 and the last page of scrapbook 2
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId1.toString(), createdPages1.get(0).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId1.toString(), createdPages1.get(1).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(2).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                // TAB B locks the last page of scrapbook 1 and the first 2 pages of scrapbook 2
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId1.toString(), createdPages1.get(2).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(0).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(1).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB);
                })
                // TAB A lock the last page of scrapbook 2
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(2).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                // TAB B tries to start modifying a page owned by TAB A
                .compose(createdPage -> {
                    final List<Pair<String, String>> pageIdentifications = new ArrayList<>();
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(0).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(1).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId2.toString(), createdPages2.get(2).getId()));
                    final Promise<Void> promise = Promise.promise();
                    final List<Future> futures = pageIdentifications.stream()
                            .map(pi -> new AcquirePageLockRequest(pi.getKey(), pi.getValue(), 1))
                            .map(req -> scrapbookService.startModification(req, userTabInfosB))
                            .collect(Collectors.toList());
                    CompositeFuture.join(futures).onComplete(e -> {
                        if (e.succeeded()) {
                            // verify that the request is denied
                            context.assertTrue(futures.stream()
                                            .map(f -> (StartScrapbookPageModificationResponse) f.result())
                                            .map(StartScrapbookPageModificationResponse::getError)
                                            .allMatch(error -> ScrapbookService.ErrorCodes.LOCK_NOT_OWNED_BYTAB.getCode().equals(error)),
                                    "Should not have been able to lock any page"
                            );
                        }
                        promise.complete();
                    });
                    return promise.future();
                })
                // TAB A tries to start modifying a page owned by TAB B
                .compose(createdPage -> {
                    final List<Pair<String, String>> pageIdentifications = new ArrayList<>();
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(2).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId2.toString(), createdPages2.get(0).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId2.toString(), createdPages2.get(1).getId()));
                    final Promise<Void> promise = Promise.promise();
                    final List<Future> futures = pageIdentifications.stream()
                            .map(pi -> new AcquirePageLockRequest(pi.getKey(), pi.getValue(), 1))
                            .map(req -> scrapbookService.startModification(req, userTabInfosA))
                            .collect(Collectors.toList());
                    CompositeFuture.join(futures).onComplete(e -> {
                        if (e.succeeded()) {
                            // verify that the request is denied
                            context.assertTrue(futures.stream()
                                            .map(f -> (StartScrapbookPageModificationResponse) f.result())
                                            .map(StartScrapbookPageModificationResponse::getError)
                                            .allMatch(error -> ScrapbookService.ErrorCodes.LOCK_NOT_OWNED_BYTAB.getCode().equals(error)),
                                    "Should not have been able to lock any page"
                            );
                        }
                        promise.complete();
                    });
                    return promise.future();
                })
                // TAB A releases all her locks on scrapbook 1
                .compose(createdPage -> scrapbookService.endModification(createdPages1.get(0).getId(), userTabInfosA))
                .compose(createdPage -> scrapbookService.endModification(createdPages1.get(1).getId(), userTabInfosA))
                // TAB B tries to start modifying a page previously owned by TAB A
                .compose(createdPage -> {
                    final List<Pair<String, String>> pageIdentifications = new ArrayList<>();
                    // tabB tries to start modifying page 1 of scrapbook 1
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(0).getId()));
                    // tabB tries to start modifying page 2 of scrapbook 1
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(1).getId()));
                    final Promise<Void> promise = Promise.promise();
                    final List<Future> futures = pageIdentifications.stream()
                            .map(pi -> new AcquirePageLockRequest(pi.getKey(), pi.getValue(), 1))
                            .map(req -> scrapbookService.startModification(req, userTabInfosB))
                            .collect(Collectors.toList());
                    CompositeFuture.join(futures).onComplete(e -> {
                        // verify that the request is accepted
                        if (e.succeeded()) {
                            promise.complete();
                        } else {
                            promise.fail("Should have been able to lock all the pages on scrapbook 1");
                        }
                    });
                    return promise.future();
                })
                // TAB B tries to modify a page still owned by TAB A
                // tabB tries to start modifying page 3 of scrapbook 2
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(2).getId(), 1);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB).onComplete(e -> {
                        if (e.succeeded()) {
                            // verify that the request is denied
                            final StartScrapbookPageModificationResponse res = e.result();
                            context.assertTrue(ScrapbookService.ErrorCodes.LOCK_NOT_OWNED_BYTAB.getCode().equals(res.getError()),
                                    "Should not have been able to lock page"
                            );
                        }
                    });
                })
                // tabB tries to start modifying page 3 of scrapbook 2 with force flag
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(2).getId(), 1);
                    return scrapbookService.startModification(startModifRequest, new ScrapbookService.UserTabinfos(userTabInfosB.getUserInfos(), userTabInfosB.getTabId(), true)).onComplete(e -> {
                        if (e.succeeded()) {
                            // verify that the request is denied
                            final StartScrapbookPageModificationResponse res = e.result();
                            context.assertFalse(ScrapbookService.ErrorCodes.LOCK_NOT_OWNED_BYTAB.getCode().equals(res.getError()),
                                    "Should have been able to lock page"
                            );
                        }
                    });
                })
                .onComplete(context.asyncAssertSuccess());
    }

    /**
     * <u>GOAL</u> : Should sanitize html in text layer
     *
     * <u>STEPS</u> :
     * <ol>
     *     <li>Create User C</li>
     *     <li>Create 1 scrapbook with 1 pages</li>
     *     <li>Create 1 text layer with unsafe attribute</li>
     *     <li>Verify html is sanitized on save</li>
     *     <li>Update 1 text layer with unsafe attribute</li>
     *     <li>Verify html is sanitized on update</li>
     * </ol>
     *
     * @param context Test context
     */
    @Test
    public void testSanitizeTextLayer(final TestContext context) {
        final UserInfos userC = test.directory().generateUser("userC");
        final List<ScrapbookPageCreationRequest> pagesCreationRequest = new ArrayList<>();
        final List<ScrapbookPageView> createdPages = new ArrayList<>();
        final StringBuilder scrapbookId = new StringBuilder();
        final ScrapbookService.UserTabinfos userTabInfos = new ScrapbookService.UserTabinfos(userC, "ID", force);
        // Create scrapbook 1
        createScrapbook(userC, "testScrapbookSanitize", "subTitle")
                .compose(id -> {
                    scrapbookId.append(id);
                    return createLayerWithBadHtml(1, scrapbookId, pagesCreationRequest, createdPages, userC);
                })
                .compose(createdPage -> {
                    return scrapbookService.getPage(createdPages.get(0).getId(), userC).compose(page -> {
                        log.info("Scrapbook with html sanitized after creation: " + Json.encode(page));
                        context.assertEquals(1, page.getLayers().size());
                        final String html = page.getLayers().get(0).getMedia().getSrc();
                        context.assertFalse(html.contains("ng-load"));
                        context.assertFalse(html.contains("onclick"));
                        context.assertFalse(html.contains("javascript:"));
                        context.assertTrue(html.contains("style="));
                        context.assertTrue(html.contains("class="));
                        context.assertTrue(html.contains("alt="));
                        context.assertTrue(html.contains("src="));
                        context.assertTrue(html.contains("href="));
                        return Future.succeededFuture(createdPage);
                    });
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId.toString(), createdPages.get(0).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfos);
                })
                .compose(createdPage -> {
                    final ScrapbookPageUpdateRequest updateRequest = new ScrapbookPageUpdateRequest(
                            createLayersWithBadHtml(), "coucou", "tata", 1
                    );
                    return scrapbookService.updatePage(scrapbookId.toString(), createdPages.get(0).getId(), updateRequest, userTabInfos, null);
                }).compose(createdPage -> {
                    return scrapbookService.getPage(createdPages.get(0).getId(), userC).compose(page -> {
                        log.info("Scrapbook with html sanitized after update: " + Json.encode(page));
                        context.assertEquals(1, page.getLayers().size());
                        final String html = page.getLayers().get(0).getMedia().getSrc();
                        context.assertFalse(html.contains("ng-load"));
                        context.assertFalse(html.contains("onclick"));
                        context.assertFalse(html.contains("javascript:"));
                        context.assertTrue(html.contains("style="));
                        context.assertTrue(html.contains("class="));
                        context.assertTrue(html.contains("alt="));
                        context.assertTrue(html.contains("src="));
                        context.assertTrue(html.contains("href="));
                        return Future.succeededFuture(createdPage);
                    });
                })
                .onComplete(context.asyncAssertSuccess());
    }

    /**
     * <u>GOAL</u> : Page cannot be updated by a tab who does not have a lock on it (for the same user)
     *
     * <u>STEPS</u> :
     * <ol>
     *     <li>Create user with 2 tabs: tabA & tabB</li>
     *     <li>tabA creates 2 scrapbooks with 3 pages each</li>
     *     <li>tabA locks the first 2 pages of scrapbook 1 and the last page of scrapbook 2</li>
     *     <li>tabB locks the last page of scrapbook 1 and the first 2 pages of scrapbook 2</li>
     *     <li>tabB tries to start modifying a page owned by tabA</li>
     *     <li>verify that the request is denied</li>
     *     <li>tabA tries to start modifying a page owned by tabB</li>
     *     <li>verify that the request is denied</li>
     *     <li>tabA releases all her locks on scrapbook 1 but keeps her locks on scrapbook 2</li>
     *
     *     <li>tabB tries to start modifying page 1 of scrapbook 1</li>
     *     <li>verify that the request is accepted and the version of the page is incremented</li>
     *     <li>tabB tries to start modifying page 2 of scrapbook 1</li>
     *     <li>verify that the request is accepted and the version of the page is incremented</li>
     *     <li>tabB tries to start modifying page 3 of scrapbook 2</li>
     *     <li>verify that the request is denied</li>
     *     <li>tabB tries to start modifying page 3 of scrapbook 2 with force flag</li>
     *     <li>verify that the request is accepted</li>
     *
     * </ol>
     * @param context Test context
     */
    @Test
    public void testPageLocksByTabs(final TestContext context) {
        final UserInfos user = test.directory().generateUser("contributorLockByTab");
        final List<ScrapbookPageCreationRequest> pagesCreationRequest1 = new ArrayList<>();
        final List<ScrapbookPageCreationRequest> pagesCreationRequest2 = new ArrayList<>();
        final List<ScrapbookPageView> createdPages1 = new ArrayList<>();
        final List<ScrapbookPageView> createdPages2 = new ArrayList<>();
        final StringBuilder scrapbookId1 = new StringBuilder();
        final StringBuilder scrapbookId2 = new StringBuilder();
        final String tabIdA = "TAB_A";
        final String tabIdB = "TAB_B";
        final ScrapbookPageUpdateRequest updateRequest = new ScrapbookPageUpdateRequest(
                createRandomLayers(), "coucou", "tata", 0
        );
        final ScrapbookService.UserTabinfos userTabInfosA = new ScrapbookService.UserTabinfos(user, tabIdA, force);
        final ScrapbookService.UserTabinfos userTabInfosB = new ScrapbookService.UserTabinfos(user, tabIdB, force);
        // Create scrapbook 1
        createScrapbook(user, "testPageLockPreventUpdatingAPage1", "subTitle")
                .onSuccess(scrapbookId1::append)
                .compose(e -> createRandomPage(1, scrapbookId1, pagesCreationRequest1, createdPages1, user))
                .compose(id -> createRandomPage(2, scrapbookId1, pagesCreationRequest1, createdPages1, user))
                .compose(id -> createRandomPage(3, scrapbookId1, pagesCreationRequest1, createdPages1, user))
                // Create scrapbook 2
                .compose(e -> createScrapbook(user, "testPageLockPreventUpdatingAPage2", "subTitle"))
                .onSuccess(scrapbookId2::append)
                .compose(e -> createRandomPage(1, scrapbookId2, pagesCreationRequest2, createdPages2, user))
                .compose(id -> createRandomPage(2, scrapbookId2, pagesCreationRequest2, createdPages2, user))
                .compose(id -> createRandomPage(3, scrapbookId2, pagesCreationRequest2, createdPages2, user))
                // TAB A locks the first 2 pages of scrapbook 1 and the last page of scrapbook 2
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId1.toString(), createdPages1.get(0).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId1.toString(), createdPages1.get(1).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(2).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                // TAB B locks the last page of scrapbook 1 and the first 2 pages of scrapbook 2
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId1.toString(), createdPages1.get(2).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(0).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB);
                })
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(1).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB);
                })
                // TAB A lock the last page of scrapbook 2
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(2).getId(), 0);
                    return scrapbookService.startModification(startModifRequest, userTabInfosA);
                })
                // TAB B tries to start modifying a page owned by TAB A
                .compose(createdPage -> {
                    final List<Pair<String, String>> pageIdentifications = new ArrayList<>();
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(0).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(1).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId2.toString(), createdPages2.get(2).getId()));
                    final Promise<Void> promise = Promise.promise();
                    final List<Future> futures = pageIdentifications.stream()
                            .map(pi -> new AcquirePageLockRequest(pi.getKey(), pi.getValue(), 1))
                            .map(req -> scrapbookService.startModification(req, userTabInfosB))
                            .collect(Collectors.toList());
                    CompositeFuture.join(futures).onComplete(e -> {
                        if(e.succeeded()) {
                            // verify that the request is denied
                            context.assertTrue(futures.stream()
                                            .map(f -> (StartScrapbookPageModificationResponse) f.result())
                                            .map(StartScrapbookPageModificationResponse::getError)
                                            .allMatch(error -> ScrapbookService.ErrorCodes.LOCK_NOT_OWNED_BYTAB.getCode().equals(error)),
                                    "Should not have been able to lock any page"
                            );
                        }
                        promise.complete();
                    });
                    return promise.future();
                })
                // TAB A tries to start modifying a page owned by TAB B
                .compose(createdPage -> {
                    final List<Pair<String, String>> pageIdentifications = new ArrayList<>();
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(2).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId2.toString(), createdPages2.get(0).getId()));
                    pageIdentifications.add(Pair.of(scrapbookId2.toString(), createdPages2.get(1).getId()));
                    final Promise<Void> promise = Promise.promise();
                    final List<Future> futures = pageIdentifications.stream()
                            .map(pi -> new AcquirePageLockRequest(pi.getKey(), pi.getValue(), 1))
                            .map(req -> scrapbookService.startModification(req, userTabInfosA))
                            .collect(Collectors.toList());
                    CompositeFuture.join(futures).onComplete(e -> {
                        if(e.succeeded()) {
                            // verify that the request is denied
                            context.assertTrue(futures.stream()
                                            .map(f -> (StartScrapbookPageModificationResponse) f.result())
                                            .map(StartScrapbookPageModificationResponse::getError)
                                            .allMatch(error -> ScrapbookService.ErrorCodes.LOCK_NOT_OWNED_BYTAB.getCode().equals(error)),
                                    "Should not have been able to lock any page"
                            );
                        }
                        promise.complete();
                    });
                    return promise.future();
                })
                // TAB A releases all her locks on scrapbook 1
                .compose(createdPage -> scrapbookService.endModification(createdPages1.get(0).getId(), userTabInfosA))
                .compose(createdPage -> scrapbookService.endModification(createdPages1.get(1).getId(), userTabInfosA))
                // TAB B tries to start modifying a page previously owned by TAB A
                .compose(createdPage -> {
                    final List<Pair<String, String>> pageIdentifications = new ArrayList<>();
                    // tabB tries to start modifying page 1 of scrapbook 1
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(0).getId()));
                    // tabB tries to start modifying page 2 of scrapbook 1
                    pageIdentifications.add(Pair.of(scrapbookId1.toString(), createdPages1.get(1).getId()));
                    final Promise<Void> promise = Promise.promise();
                    final List<Future> futures = pageIdentifications.stream()
                            .map(pi -> new AcquirePageLockRequest(pi.getKey(), pi.getValue(), 1))
                            .map(req -> scrapbookService.startModification(req, userTabInfosB))
                            .collect(Collectors.toList());
                    CompositeFuture.join(futures).onComplete(e -> {
                        // verify that the request is accepted
                        if(e.succeeded()) {
                            promise.complete();
                        } else {
                            promise.fail("Should have been able to lock all the pages on scrapbook 1");
                        }
                    });
                    return promise.future();
                })
                // TAB B tries to modify a page still owned by TAB A
                // tabB tries to start modifying page 3 of scrapbook 2
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(2).getId(), 1);
                    return scrapbookService.startModification(startModifRequest, userTabInfosB).onComplete(e -> {
                        if(e.succeeded()) {
                            // verify that the request is denied
                            final StartScrapbookPageModificationResponse res = e.result();
                            context.assertTrue(ScrapbookService.ErrorCodes.LOCK_NOT_OWNED_BYTAB.getCode().equals(res.getError()),
                                    "Should not have been able to lock page"
                            );
                        }
                    });
                })
                // tabB tries to start modifying page 3 of scrapbook 2 with force flag
                .compose(createdPage -> {
                    final AcquirePageLockRequest startModifRequest =
                            new AcquirePageLockRequest(scrapbookId2.toString(), createdPages2.get(2).getId(), 1);
                    return scrapbookService.startModification(startModifRequest, new ScrapbookService.UserTabinfos(userTabInfosB.getUserInfos(), userTabInfosB.getTabId(), true)).onComplete(e -> {
                        if(e.succeeded()) {
                            // verify that the request is denied
                            final StartScrapbookPageModificationResponse res = e.result();
                            context.assertFalse(ScrapbookService.ErrorCodes.LOCK_NOT_OWNED_BYTAB.getCode().equals(res.getError()),
                                    "Should have been able to lock page"
                            );
                        }
                    });
                })
                .onComplete(context.asyncAssertSuccess());
    }


    private Future<ScrapbookPageView> createRandomPage(final Integer index, final StringBuilder scrapbookId,
                                                       final List<ScrapbookPageCreationRequest> pagesCreationRequest,
                                                       final List<ScrapbookPageView> createPages,
                                                       final UserInfos user) {
        final int targetIndex = index == null ? pagesCreationRequest.size() + 1 : index;
        final String background = random.nextBoolean() ? "http://my.img.com/tutu.jpg" : null;
        final String backgroundColor = colors[random.nextInt(colors.length)];
        final ScrapbookPageCreationRequest request = new ScrapbookPageCreationRequest(
                scrapbookId.toString(),
                new ScrapbookPageCreationMetadata(index, createRandomLayers(), background, backgroundColor));
        pagesCreationRequest.add(targetIndex - 1, request);
        return scrapbookService.createPage(request, user).onSuccess(createdPage -> createPages.add(targetIndex - 1, createdPage));
    }

    private List<PageLayerView> createLayersWithBadHtml() {
        final List<PageLayerView> layers = new ArrayList<>();
        final String html =
                "<div ng-load=\"$eval.constructor('alert(0)')()\" onclick=\"dsfsdfs\" class=\"test\" style=\"test\">dfsdsqd<img src=\"sdfsdfsdf\" alt=\"qsdsqdqsd\"/><a href=\"sqdsdqsd\"/><a href=\"javascript:\"/></div>";
        layers.add(new PageLayerView(0, 0, 0, 0, 0, new PageMediaView("text", html)));
        return layers;
    }

    private Future<ScrapbookPageView> createLayerWithBadHtml(final Integer index, final StringBuilder scrapbookId,
                                                             final List<ScrapbookPageCreationRequest> pagesCreationRequest,
                                                             final List<ScrapbookPageView> createPages,
                                                             final UserInfos user) {
        final int targetIndex = index == null ? pagesCreationRequest.size() + 1 : index;
        final String background = random.nextBoolean() ? "http://my.img.com/tutu.jpg" : null;
        final String backgroundColor = colors[random.nextInt(colors.length)];
        final ScrapbookPageCreationRequest request = new ScrapbookPageCreationRequest(
                scrapbookId.toString(),
                new ScrapbookPageCreationMetadata(index, createLayersWithBadHtml(), background, backgroundColor));
        pagesCreationRequest.add(targetIndex - 1, request);
        return scrapbookService.createPage(request, user).onSuccess(createdPage -> createPages.add(targetIndex - 1, createdPage));
    }

    private Future<List<ScrapbookPageView>> assertCreatePageMatchCreationRequest(
            int pageIndex, List<ScrapbookPageCreationRequest> pagesCreationRequest,
            final ScrapbookPageView createdPage, final UserInfos user,
            final int nbPages,
            final TestContext context) {
        final ScrapbookPageCreationRequest page = pagesCreationRequest.get(pageIndex - 1);
        context.assertEquals(0, createdPage.getVersion());
        assertSameScrapbookData(page, createdPage, context);
        return scrapbookService.getPages(
                new ScrapbookPageSearchRequest(page.getScrapbookId(), null, null, null),
                user
        ).onSuccess(pages -> {
            context.assertEquals(nbPages, pages.size(), "Scrapbook should have " + nbPages + " page(s)");
            assertSameScrapbookData(pagesCreationRequest.get(pageIndex - 1), pages.get(pageIndex - 1), context);
        });
    }


    private void assertSameScrapbookData(ScrapbookPageUpdateRequest pageData, ScrapbookPageView scrapbookPageView, TestContext context) {
        context.assertEquals(pageData.getBackground(), scrapbookPageView.getBackground(), "background differ");
        context.assertEquals(pageData.getBackgroundColor(), scrapbookPageView.getBackgroundColor(), "background colors differ");
        assertSameLayers(pageData.getLayers(), scrapbookPageView.getLayers(), context, "");
    }

    private void assertSameScrapbookData(ScrapbookPageCreationRequest page, ScrapbookPageView scrapbookPageView, TestContext context) {
        assertSameScrapbookData(page, scrapbookPageView, context, null);
    }

    private void assertSameScrapbookData(ScrapbookPageCreationRequest page, ScrapbookPageView scrapbookPageView, TestContext context, final String message) {
        final String prefix = message == null ? "" : message + " : ";
        final ScrapbookPageCreationMetadata pageData = page.getPageData();
        context.assertEquals(pageData.getBackground(), scrapbookPageView.getBackground(), prefix + "background differ");
        context.assertEquals(pageData.getBackgroundColor(), scrapbookPageView.getBackgroundColor(), prefix + "background colors differ");
        assertSameLayers(pageData.getLayers(), scrapbookPageView.getLayers(), context, prefix);
    }

    private void assertSameLayers(List<PageLayerView> expectedLayers, List<PageLayerView> actualLayers, TestContext context, String message) {
        context.assertEquals(expectedLayers, actualLayers, message + "layers are different");
    }

    private List<PageLayerView> createRandomLayers() {
        final List<PageLayerView> layers = new ArrayList<>();
        final int nbLayers = random.nextInt(10);
        for (int i = 0; i < nbLayers; i++) {
            layers.add(createRandomLayer());
        }
        return layers;
    }

    private PageLayerView createRandomLayer() {
        final PageMediaView media;
        if (random.nextBoolean()) {
            media = new PageMediaView("img", "media" + currentTimeMillis());
        } else {
            media = null;
        }
        return new PageLayerView(
                random.nextInt(100), random.nextInt(100),
                random.nextInt(100), random.nextInt(100),
                random.nextInt(100),
                media);
    }

    public Future<String> createScrapbook(final UserInfos user, final String title, final String subTitle) {
        final Promise<String> promiseCreateScrapbook = Promise.promise();
        final JsonObject scrapbookData = new JsonObject()
                .put("title", title)
                .put("subTitle", subTitle)
                .put("name", title);
        scrapbookService.createScrapbook(user, scrapbookData, event -> {
            if (event.isLeft()) {
                promiseCreateScrapbook.fail(event.left().getValue());
            } else {
                promiseCreateScrapbook.complete(event.right().getValue().getString("_id"));
            }
        });
        return promiseCreateScrapbook.future();
    }

    private static ScrapbookPageUpdateRequest updateRequestForVersion(final ScrapbookPageUpdateRequest request, final int version) {
        return new ScrapbookPageUpdateRequest(request.getLayers(), request.getBackground(), request.getBackgroundColor(), version);
    }

}
