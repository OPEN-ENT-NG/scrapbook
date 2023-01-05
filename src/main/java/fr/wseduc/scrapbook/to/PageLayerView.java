package fr.wseduc.scrapbook.to;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.vertx.core.json.JsonObject;

@JsonIgnoreProperties(ignoreUnknown = true)
public class PageLayerView {
    private final int x;
    private final int y;
    private final int z;
    private final Integer w;
    private final Integer h;
    private final PageMediaView media;

    @JsonCreator
    public PageLayerView(@JsonProperty("x") final int x,
                         @JsonProperty("y") final int y,
                         @JsonProperty("z") final int z,
                         @JsonProperty("w") final Integer w,
                         @JsonProperty("h") final Integer h,
                         @JsonProperty("media") final PageMediaView media) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
        this.h = h;
        this.media = media;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public Integer getW() {
        return w;
    }

    public Integer getH() {
        return h;
    }

    public PageMediaView getMedia() {
        return media;
    }
}
