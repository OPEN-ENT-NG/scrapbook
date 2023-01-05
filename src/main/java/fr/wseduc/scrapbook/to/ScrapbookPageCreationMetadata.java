package fr.wseduc.scrapbook.to;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

 import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class ScrapbookPageCreationMetadata {
    private final Integer index;
    private final List<PageLayerView> layers;
    private final String background;
    private final String backgroundColor;

    @JsonCreator
    public ScrapbookPageCreationMetadata(@JsonProperty("index") final Integer index,
                                         @JsonProperty("layers") final List<PageLayerView> layers,
                                         @JsonProperty("background") final String background,
                                         @JsonProperty("backgroundColor") final String backgroundColor) {
        this.index = index;
        this.layers = layers;
        this.background = background;
        this.backgroundColor = backgroundColor;
    }

    public Integer getIndex() {
        return index;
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
}
