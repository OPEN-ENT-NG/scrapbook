package fr.wseduc.scrapbook.to;

import fr.wseduc.scrapbook.services.ScrapbookService;

public class ScrapbookDeletePageResponse {
    private final boolean success;
    private final String message;

    private static final ScrapbookDeletePageResponse OK = new ScrapbookDeletePageResponse(true, null);

    private ScrapbookDeletePageResponse(boolean success, String message) {
        this.success = success;
        this.message = message;
    }

    public static ScrapbookDeletePageResponse ok() {
        return OK;
    }
    public static ScrapbookDeletePageResponse error(final ScrapbookService.ErrorCodes reason) {
        return new ScrapbookDeletePageResponse(false, reason.getCode());
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }
}
