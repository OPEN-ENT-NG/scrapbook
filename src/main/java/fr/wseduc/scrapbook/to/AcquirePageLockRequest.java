package fr.wseduc.scrapbook.to;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public class AcquirePageLockRequest {
    private final String scrapbookId;
    private final String pageId;
    private final long version;

    @JsonCreator
    public AcquirePageLockRequest(@JsonProperty("scrapbookId") String scrapbookId,
                                  @JsonProperty("pageId") String pageId,
                                  @JsonProperty("version") long version) {
        this.scrapbookId = scrapbookId;
        this.pageId = pageId;
        this.version = version;
    }

    public String getScrapbookId() {
        return scrapbookId;
    }

    public String getPageId() {
        return pageId;
    }

    public long getVersion() {
        return version;
    }
}
