package org.cloudburstmc.server.blockentity.data;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.nbt.NbtTagType;
import org.cloudburstmc.server.nbt.annotation.NbtCodec;
import org.cloudburstmc.server.nbt.annotation.NbtTag;
import org.cloudburstmc.server.nbt.codec.BlockPositionCodec;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class CloudBeehiveData extends CloudBlockEntityData {

    @JsonProperty("Occupants")
    @NbtTag(element = NbtTagType.COMPOUND)
    private List<StoredBeeData> occupants = new ArrayList<>();

    @JsonProperty("Cloudburst.MaxEntities")
    private int maximum = 3;

    @JsonProperty("Cloudburst.FlowerPos")
    @NbtCodec(BlockPositionCodec.class)
    private Vector3i flower;
}
