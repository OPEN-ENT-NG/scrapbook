package fr.wseduc.scrapbook.to;

import fr.wseduc.scrapbook.services.ScrapbookService;

public class KeepAliveResponse {
    private final boolean success;
    private final String error;

    private KeepAliveResponse(boolean success, String error) {
        this.success = success;
        this.error = error;
    }

    public static KeepAliveResponse ok() {
        return new KeepAliveResponse(true, null);
    }
    public static KeepAliveResponse error(final ScrapbookService.ErrorCodes error) {
        return new KeepAliveResponse(false, error.getCode());
    }

    public boolean isSuccess() {
        return success;
    }

    public String getError() {
        return error;
    }
}
