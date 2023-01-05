package fr.wseduc.scrapbook.to;

import java.util.List;

public class ScrapbookPageSearchRequest {
    private final String scrapbookId;
    private final Integer fromIndex;
    private final Integer toIndex;
    private final List<String> pagesId;

    public ScrapbookPageSearchRequest(String scrapbookId, Integer fromIndex, Integer toIndex, List<String> pagesId) {
        this.scrapbookId = scrapbookId;
        this.fromIndex = fromIndex;
        this.toIndex = toIndex;
        this.pagesId = pagesId;
    }

    public String getScrapbookId() {
        return scrapbookId;
    }

    public Integer getFromIndex() {
        return fromIndex;
    }

    public Integer getToIndex() {
        return toIndex;
    }

    public List<String> getPagesId() {
        return pagesId;
    }
}
