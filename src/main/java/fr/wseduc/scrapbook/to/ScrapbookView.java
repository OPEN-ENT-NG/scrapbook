package fr.wseduc.scrapbook.to;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public class ScrapbookView {
    private final String id;
    private final String title;
    private final String subTitle;
    private final String icon;
    private final List<String> pageOrder;

    @JsonCreator
    public ScrapbookView(@JsonProperty("id") final String id,
                         @JsonProperty("title") final String title,
                         @JsonProperty("subTitle") final String subTitle,
                         @JsonProperty("icon") final String icon,
                         @JsonProperty("pageOrder") final List<String> pageOrder) {
        this.id = id;
        this.title = title;
        this.subTitle = subTitle;
        this.icon = icon;
        this.pageOrder = pageOrder;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getSubTitle() {
        return subTitle;
    }

    public String getIcon() {
        return icon;
    }

    public List<String> getPageOrder() {
        return pageOrder;
    }
}
