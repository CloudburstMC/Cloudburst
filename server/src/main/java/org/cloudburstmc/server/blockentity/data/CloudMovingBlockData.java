package org.cloudburstmc.server.blockentity.data;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.nbt.client.NbtClient;

@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
public class CloudMovingBlockData extends CloudBlockEntityData {

    @NbtClient
    @JsonProperty("movingBlock")
    private BlockState movingBlock = BlockStates.AIR;

    @NbtClient
    @JsonProperty("movingBlockExtra")
    private BlockState movingBlockExtra = BlockStates.AIR;

    @NbtClient
    @JsonProperty("movingEntity")
    private NbtMap movingEntity;

    @NbtClient
    @JsonProperty("expanding")
    private boolean extending;

    @JsonProperty("source")
    private boolean source;

    @JsonProperty("progress")
    private float progress;

    @JsonIgnore
    private Direction direction = Direction.DOWN;

    @JsonIgnore
    private Vector3i piston;
}
