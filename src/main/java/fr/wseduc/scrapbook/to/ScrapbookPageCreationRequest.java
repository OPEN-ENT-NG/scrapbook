package fr.wseduc.scrapbook.to;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public class ScrapbookPageCreationRequest {
    private final String scrapbookId;
     private final ScrapbookPageCreationMetadata pageData;

    @JsonCreator
    public ScrapbookPageCreationRequest(@JsonProperty("scrapbookId") String scrapbookId,
                                        @JsonProperty("pageData") ScrapbookPageCreationMetadata pageData) {
        this.scrapbookId = scrapbookId;
        this.pageData = pageData;
    }

    public String getScrapbookId() {
        return scrapbookId;
    }

    public ScrapbookPageCreationMetadata getPageData() {
        return pageData;
    }
}
