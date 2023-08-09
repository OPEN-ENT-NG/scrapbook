package fr.wseduc.scrapbook.to;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.entcore.common.utils.HtmlUtils;

import java.util.Objects;

@JsonIgnoreProperties(ignoreUnknown = true)
public class PageMediaView {
    private final String type;
    private final String src;

    @JsonCreator
    public PageMediaView(@JsonProperty("type") final String type, @JsonProperty("src") String src) {
        this.type = type;
        if("text".equals(type)){
            this.src = HtmlUtils.removeUnsafeAttributes(src);
        }else{
            this.src = src;
        }
    }

    public String getType() {
        return type;
    }

    public String getSrc() {
        return src;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PageMediaView that = (PageMediaView) o;
        return type.equals(that.type) && src.equals(that.src);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, src);
    }
}
