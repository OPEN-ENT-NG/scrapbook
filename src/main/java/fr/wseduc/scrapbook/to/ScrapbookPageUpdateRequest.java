package fr.wseduc.scrapbook.to;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class ScrapbookPageUpdateRequest {
    private final List<PageLayerView> layers;
    private final String background;
    private final String backgroundColor;
    private final int version;

    public ScrapbookPageUpdateRequest(@JsonProperty("layers") final List<PageLayerView> layers,
                                      @JsonProperty("background") final String background,
                                      @JsonProperty("backgroundColor") final String backgroundColor,
                                      @JsonProperty("version") final int version) {
        this.layers = layers;
        this.background = background;
        this.backgroundColor = backgroundColor;
        this.version = version;
    }

    public List<PageLayerView> getLayers() {
        return layers;
    }

    public String getBackground() {
        return background;
    }

    public String getBackgroundColor() {
        return backgroundColor;
    }

    public int getVersion() {
        return version;
    }
}
