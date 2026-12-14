package org.cloudburstmc.server.entity.data;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.cloudburstmc.server.nbt.ExtensibleNbtData;

@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class CloudBeeProperties extends ExtensibleNbtData {

    @JsonProperty("minecraft:has_nectar")
    private boolean nectar;
}
