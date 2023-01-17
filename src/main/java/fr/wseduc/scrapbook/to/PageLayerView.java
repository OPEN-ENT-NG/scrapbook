package fr.wseduc.scrapbook.to;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PageLayerView that = (PageLayerView) o;
        return x == that.x && y == that.y && z == that.z && Objects.equals(w, that.w) && Objects.equals(h, that.h) && Objects.equals(media, that.media);
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y, z, w, h, media);
    }
}
