package org.cloudburstmc.server.blockentity.data;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.cloudburstmc.server.nbt.NbtTagType;
import org.cloudburstmc.server.nbt.annotation.NbtTag;
import org.cloudburstmc.server.nbt.client.NbtClient;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
public class CloudPistonData extends CloudBlockEntityData {

    @NbtClient
    @JsonProperty("Progress")
    private float progress;

    @NbtClient
    @JsonProperty("LastProgress")
    private float lastProgress;

    @NbtClient
    @JsonProperty("State")
    private byte state;

    @NbtClient
    @JsonProperty("NewState")
    private byte newState;

    @NbtClient
    @JsonProperty("Sticky")
    private boolean sticky;

    @NbtClient
    @JsonProperty("AttachedBlocks")
    @NbtTag(value = NbtTagType.LIST, element = NbtTagType.INT)
    private List<Integer> attachedBlocks = new ArrayList<>();

    @NbtClient
    @JsonProperty("BreakBlocks")
    @NbtTag(value = NbtTagType.LIST, element = NbtTagType.INT)
    private List<Integer> breakBlocks = new ArrayList<>();
}
