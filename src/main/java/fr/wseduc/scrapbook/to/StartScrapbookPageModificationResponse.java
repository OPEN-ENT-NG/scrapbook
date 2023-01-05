package fr.wseduc.scrapbook.to;

import fr.wseduc.scrapbook.services.ScrapbookService;

public class StartScrapbookPageModificationResponse {
    private final boolean success;
    private final String error;
    private final ScrapbookPageView page;

    private StartScrapbookPageModificationResponse(boolean success, String error, ScrapbookPageView page) {
        this.success = success;
        this.error = error;
        this.page = page;
    }
    public static StartScrapbookPageModificationResponse ok(ScrapbookPageView page) {
        return new StartScrapbookPageModificationResponse(true, null,page);
    }
    public static StartScrapbookPageModificationResponse error(final ScrapbookService.ErrorCodes error) {
        return new StartScrapbookPageModificationResponse(false, error.getCode(), null);
    }
    public static StartScrapbookPageModificationResponse error(final ScrapbookService.ErrorCodes error, final ScrapbookPageView page) {
        return new StartScrapbookPageModificationResponse(false, error.getCode(), page);
    }



    public boolean isSuccess() {
        return success;
    }

    public String getError() {
        return error;
    }

    public ScrapbookPageView getPage() {
        return page;
    }
}
