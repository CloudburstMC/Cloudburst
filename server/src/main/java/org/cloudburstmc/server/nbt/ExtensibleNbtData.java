package org.cloudburstmc.server.nbt;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.EqualsAndHashCode;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Retains unmapped keys in nested data compounds.
 */
@EqualsAndHashCode
public abstract class ExtensibleNbtData {

    @JsonIgnore
    private final Map<String, Object> additional = new LinkedHashMap<>();

    @JsonAnyGetter
    public Map<String, Object> additionalProperties() {
        return this.additional;
    }

    @JsonAnySetter
    public void additionalProperty(String name, Object value) {
        this.additional.put(name, value);
    }
}
