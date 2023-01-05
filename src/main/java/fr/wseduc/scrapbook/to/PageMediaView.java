package fr.wseduc.scrapbook.to;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public class PageMediaView {
    private final String type;
    private final String src;

    @JsonCreator
    public PageMediaView(@JsonProperty("type") final String type, @JsonProperty("src") String src) {
        this.type = type;
        this.src = src;
    }

    public String getType() {
        return type;
    }

    public String getSrc() {
        return src;
    }
}
