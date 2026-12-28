package org.cloudburstmc.server.blockentity.data;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import org.cloudburstmc.api.blockentity.CopperGolemPose;
import org.cloudburstmc.server.nbt.client.NbtClient;

@EqualsAndHashCode(callSuper = true)
public class CloudCopperGolemStatueData extends CloudBlockEntityData {

    @NbtClient
    @JsonProperty("Pose")
    private int pose;

    public CloudCopperGolemStatueData() {
        this.setMovable(false);
    }

    public CopperGolemPose getPose() {
        return CopperGolemPose.byId(this.pose);
    }

    public void setPose(CopperGolemPose pose) {
        this.pose = pose.getId();
    }
}
