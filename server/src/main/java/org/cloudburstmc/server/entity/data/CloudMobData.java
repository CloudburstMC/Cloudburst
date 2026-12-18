package org.cloudburstmc.server.entity.data;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.server.inventory.CloudInventory;
import org.cloudburstmc.server.nbt.NbtTagType;
import org.cloudburstmc.server.nbt.annotation.NbtContainerSize;
import org.cloudburstmc.server.nbt.annotation.NbtPositional;
import org.cloudburstmc.server.nbt.annotation.NbtTag;

@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
public class CloudMobData extends CloudEquipmentData {

    @JsonProperty("Mainhand")
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @NbtTag(value = NbtTagType.LIST, element = NbtTagType.COMPOUND)
    @NbtContainerSize(1)
    @NbtPositional
    private Inventory mainHand = new CloudInventory(1);

    @JsonProperty("Cloudburst.NoAI")
    private Boolean noAI;
}
