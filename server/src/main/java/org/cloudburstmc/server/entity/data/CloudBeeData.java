package org.cloudburstmc.server.entity.data;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.nbt.annotation.NbtCodec;
import org.cloudburstmc.server.nbt.codec.BlockPositionCodec;

@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class CloudBeeData extends CloudAgeableMobData {

    @JsonProperty("properties")
    private CloudBeeProperties properties = new CloudBeeProperties();

    @JsonProperty("HasStung")
    private boolean stung;

    @JsonProperty("Cloudburst.FlowerPos")
    @NbtCodec(BlockPositionCodec.class)
    private Vector3i flower;

    @JsonProperty("Cloudburst.HivePos")
    @NbtCodec(BlockPositionCodec.class)
    private Vector3i hive;

    @JsonProperty("CannotEnterHiveTicks")
    private int cannotEnterHiveTicks;
}
