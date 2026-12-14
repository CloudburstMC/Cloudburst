package org.cloudburstmc.server.blockentity.data;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.nbt.ExtensibleNbtData;

@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class StoredBeeData extends ExtensibleNbtData {

    @JsonProperty("ActorIdentifier")
    private String actorIdentifier = "minecraft:bee<>";

    @JsonProperty("SaveData")
    private NbtMap entityData = NbtMap.EMPTY;

    @JsonProperty("TicksLeftToStay")
    private int ticksLeftToStay = 600;

    @JsonProperty("Cloudburst.TicksInHive")
    private int ticksInHive;
}
