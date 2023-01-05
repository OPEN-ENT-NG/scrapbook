package fr.wseduc.scrapbook.to;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class ScrapbookPageView {
    private String id;
    private List<PageLayerView> layers;
    private String background;
    private String backgroundColor;
    private int version;

    private Lock lock;

    public String getId() {
        return id;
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

    public Lock getLock() {
        return lock;
    }

    public void setId(String id) {
        this.id = id;
    }
    @JsonProperty("_id")
    public void setIdFromMongo(String id) {
        this.id = id;
    }

    public void setLayers(List<PageLayerView> layers) {
        this.layers = layers;
    }

    public void setBackground(String background) {
        this.background = background;
    }

    public void setBackgroundColor(String backgroundColor) {
        this.backgroundColor = backgroundColor;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public void setLock(Lock lock) {
        this.lock = lock;
    }
}
