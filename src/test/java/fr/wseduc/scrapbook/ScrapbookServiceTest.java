package fr.wseduc.scrapbook;

import fr.wseduc.scrapbook.services.ScrapbookMetricsRecorderFactory;
import fr.wseduc.scrapbook.services.ScrapbookService;
import fr.wseduc.scrapbook.services.impl.ScrapbookServiceMongoImpl;
import fr.wseduc.scrapbook.to.*;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.unit.TestContext;
import io.vertx.ext.unit.junit.VertxUnitRunner;
import org.entcore.common.events.EventStoreFactory;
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
    private static final Random random = new Random();
    private static final String[] colors = new String[]{null, "black", "green", "blue", "purple"};
    private static ScrapbookService scrapbookService;
    protected static final TestHelper test = TestHelper.helper();
    @ClassRule
    public static MongoDBContainer mongoDBContainer = test.database().createMongoContainer().withReuse(true);

    @BeforeClass
    public static void setUp(final TestContext context) throws Exception {
        EventStoreFactory.getFactory().setVertx(test.vertx());
        ScrapbookMetricsRecorderFactory.init(test.vertx(), new JsonObject());
        test.database().initMongo(context, mongoDBContainer);
        final JsonObject serviceConfiguration = new JsonObject();
        scrapbookService = new ScrapbookServiceMongoImpl(serviceConfiguration, test.vertx());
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
     * @param context Test context
     */
    @Test
    public void testCreatePages(final TestContext context) {
        final List<ScrapbookPageCreationRequest> pagesCreationRequest = new ArrayList<>();
        final List<ScrapbookPageView> createdPages = new ArrayList<>();
        final UserInfos user = test.directory().generateUser("contributor1");
        final List<String> scrapbookId = new ArrayList<>();
        createScrapbook(user, "testCreatePage", "subTitle")
        .compose(id -> {
            scrapbookId.add(id);
            return createRandomPage(1, scrapbookId, pagesCreationRequest, createdPages, user);
        })
        .compose(createdPage -> assertCreatePageMatchCreationRequest(1, pagesCreationRequest, createdPage, user, 1, context))
        .compose(pages -> createRandomPage(2, scrapbookId, pagesCreationRequest, createdPages, user))
        .compose(createdPage -> assertCreatePageMatchCreationRequest(2, pagesCreationRequest, createdPage, user, 2, context))
        .compose(pages -> createRandomPage(2, scrapbookId, pagesCreationRequest, createdPages, user))
        .compose(createdPage -> assertCreatePageMatchCreationRequest(2, pagesCreationRequest, createdPage, user, 3, context))
        .compose(pages -> createRandomPage(null, scrapbookId, pagesCreationRequest, createdPages, user))
        .compose(createdPage -> assertCreatePageMatchCreationRequest(4, pagesCreationRequest, createdPage, user, 4, context))
        .compose(e -> scrapbookService.getPages(new ScrapbookPageSearchRequest(scrapbookId.get(0), null, null, null), user))
        .compose(pages -> {
            final List<String> expectedOrderedPageIds = new ArrayList<>();
            for(int i = 0; i < pages.size(); i++) {
                assertSameScrapbookData(pagesCreationRequest.get(i), pages.get(i), context, "The pages fetched via /pages do not match the ones we are supposed to have");
                expectedOrderedPageIds.add(pages.get(i).getId());
            }
            final Promise<Void> promise = Promise.promise();
            scrapbookService.getScrapbook(scrapbookId.get(0), event -> {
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
     * @param context Test context
     */
    @Test
    public void testUpdaterNeedsALock(final TestContext context) {
        final List<ScrapbookPageCreationRequest> pagesCreationRequest = new ArrayList<>();
        final List<ScrapbookPageView> createdPages = new ArrayList<>();
        final UserInfos user = test.directory().generateUser("contributorA");
        final List<String> scrapbookId = new ArrayList<>();
        createScrapbook(user, "testNeedToLockBeforeEditing", "subTitle")
        .compose(id -> {
            scrapbookId.add(id);
            return createRandomPage(1, scrapbookId, pagesCreationRequest, createdPages, user);
        })
        .compose(createdPage -> {
            final ScrapbookPageUpdateRequest updateRequest = new ScrapbookPageUpdateRequest(
                    createRandomLayers(), "coucou", "tata"
            );
            return scrapbookService.updatePage(scrapbookId.get(0), createdPage.getId(), updateRequest, user);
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
     * @param context Test context
     */
    @Test
    public void testUpdateAfterGettingLock(final TestContext context) {
        final List<ScrapbookPageCreationRequest> pagesCreationRequest = new ArrayList<>();
        final List<ScrapbookPageView> createdPages = new ArrayList<>();
        final UserInfos user = test.directory().generateUser("contributorB");
        final List<String> scrapbookId = new ArrayList<>();
        final ScrapbookPageUpdateRequest updateRequest = new ScrapbookPageUpdateRequest(
                createRandomLayers(), "coucou", "tata"
        );
        createScrapbook(user, "testNeedToLockBeforeEditing", "subTitle")
        .compose(id -> {
            scrapbookId.add(id);
            return createRandomPage(1, scrapbookId, pagesCreationRequest, createdPages, user);
        })
        .compose(createdPage -> {
            final AcquirePageLockRequest startModifRequest =
                    new AcquirePageLockRequest(scrapbookId.get(0), createdPage.getId(), 0);
            return scrapbookService.startModification(startModifRequest, user);
        })
        .map(lockedResponse -> {
            context.assertTrue(lockedResponse.isSuccess())
                    .assertEquals(1, lockedResponse.getPage().getVersion())
                    .assertNotNull(lockedResponse.getPage().getLock())
                    .assertEquals(user.getUserId(), lockedResponse.getPage().getLock().getOwnerId());
            return lockedResponse.getPage();
        })
        .compose(createdPage -> {
            return scrapbookService.updatePage(scrapbookId.get(0), createdPage.getId(), updateRequest, user);
        })
        .map(updateResponse -> {
            context.assertTrue(updateResponse.isSuccess(), "Page update should have succeeded because the user got a lock");
            context.assertEquals(2, updateResponse.getPage().getVersion());
            context.assertNotNull(updateResponse.getPage().getLock());
            context.assertEquals(user.getUserId(), updateResponse.getPage().getLock().getOwnerId());
            return updateResponse;
        })
        .compose(createdPage -> scrapbookService.endModification(createdPage.getPage().getId(), user))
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

    private Future<ScrapbookPageView> createRandomPage(final Integer index, final List<String> scrapbookId,
                                                       final List<ScrapbookPageCreationRequest> pagesCreationRequest,
                                                       final List<ScrapbookPageView> createPages,
                                                       final UserInfos user) {
        final int targetIndex = index == null ? pagesCreationRequest.size() + 1 : index;
        final String background = random.nextBoolean() ? "http://my.img.com/tutu.jpg" : null;
        final String backgroundColor = colors[random.nextInt(colors.length)];
        final ScrapbookPageCreationRequest request = new ScrapbookPageCreationRequest(
                scrapbookId.get(0),
                new ScrapbookPageCreationMetadata(index, createRandomLayers(), background, backgroundColor));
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
            context.assertEquals(nbPages, pages.size(), "Scrapbook should have " + nbPages +  " page(s)");
            assertSameScrapbookData(pagesCreationRequest.get(pageIndex - 1), pages.get(pageIndex - 1), context);
        });
    }


    private void assertSameScrapbookData(ScrapbookPageUpdateRequest pageData, ScrapbookPageView scrapbookPageView, TestContext context) {
        context.assertEquals(pageData.getBackground(), scrapbookPageView.getBackground(), "background differ");
        context.assertEquals(pageData.getBackgroundColor(), scrapbookPageView.getBackgroundColor(),"background colors differ");
        assertSameLayers(pageData.getLayers(), scrapbookPageView.getLayers(), context, "");
    }

    private void assertSameScrapbookData(ScrapbookPageCreationRequest page, ScrapbookPageView scrapbookPageView, TestContext context) {
        assertSameScrapbookData(page, scrapbookPageView, context, null);
    }
    private void assertSameScrapbookData(ScrapbookPageCreationRequest page, ScrapbookPageView scrapbookPageView, TestContext context, final String message) {
        final String prefix = message == null ? "" : message + " : ";
        final ScrapbookPageCreationMetadata pageData = page.getPageData();
        context.assertEquals(pageData.getBackground(), scrapbookPageView.getBackground(), prefix + "background differ");
        context.assertEquals(pageData.getBackgroundColor(), scrapbookPageView.getBackgroundColor(),prefix + "background colors differ");
        assertSameLayers(pageData.getLayers(), scrapbookPageView.getLayers(), context, prefix);
    }

    private void assertSameLayers(List<PageLayerView> expectedLayers, List<PageLayerView> actualLayers, TestContext context, String message) {
        context.assertEquals(expectedLayers, actualLayers, message + "layers are different");
    }

    private List<PageLayerView> createRandomLayers() {
        final List<PageLayerView> layers = new ArrayList<>();
        final int nbLayers = random.nextInt(10);
        for(int i = 0; i < nbLayers; i++) {
            layers.add(createRandomLayer());
        }
        return layers;
    }

    private PageLayerView createRandomLayer() {
        final PageMediaView media;
        if(random.nextBoolean()) {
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
            if(event.isLeft()) {
                promiseCreateScrapbook.fail(event.left().getValue());
            } else {
                promiseCreateScrapbook.complete(event.right().getValue().getString("_id"));
            }
        });
        return promiseCreateScrapbook.future();
    }

}
