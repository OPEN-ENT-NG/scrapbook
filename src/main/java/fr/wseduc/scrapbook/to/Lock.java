package fr.wseduc.scrapbook.to;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public class Lock {
    private final String ownerId;
    private final String ownerName;
    private final long created;
    private final long lastUsed;

    @JsonCreator
    public Lock(@JsonProperty("ownerId") final String ownerId,
                @JsonProperty("ownerName") final String ownerName,
                @JsonProperty("created") final long created,
                @JsonProperty("lastUsed") final long lastUsed) {
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.created = created;
        this.lastUsed = lastUsed;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public long getCreated() {
        return created;
    }

    public long getLastUsed() {
        return lastUsed;
    }
}
