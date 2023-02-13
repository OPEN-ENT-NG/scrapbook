package fr.wseduc.scrapbook.to;

import fr.wseduc.scrapbook.services.ScrapbookService;

public class ScrapbookPageUpdateResponse {
    private final boolean success;
    private final String message;
    private final ScrapbookPageView page;

    private ScrapbookPageUpdateResponse(boolean success, String message, final ScrapbookPageView page) {
        this.success = success;
        this.message = message;
        this.page = page;
    }

    public static ScrapbookPageUpdateResponse ok(final ScrapbookPageView page) {
        return new ScrapbookPageUpdateResponse(true, null, page);
    }
    public static ScrapbookPageUpdateResponse error(final ScrapbookService.ErrorCodes reason) {
        return new ScrapbookPageUpdateResponse(false, reason.getCode(), null);
    }
    public static ScrapbookPageUpdateResponse error(final ScrapbookService.ErrorCodes reason, final ScrapbookPageView page) {
        return new ScrapbookPageUpdateResponse(false, reason.getCode(), page);
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    public ScrapbookPageView getPage() {
        return page;
    }
}
