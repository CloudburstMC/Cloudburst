package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.blockentity.Piston;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.blockentity.data.CloudPistonData;
import org.cloudburstmc.server.nbt.ServerNbt;
import org.cloudburstmc.server.nbt.client.ClientNbtWriter;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;

import java.util.ArrayList;
import java.util.List;

public class PistonBlockEntity extends BaseBlockEntity implements Piston {

    private static final byte RETRACTED = 0;
    private static final byte EXTENDING = 1;
    private static final byte EXTENDED = 2;
    private static final byte RETRACTING = 3;

    private final CloudPistonData persistenceState;

    public PistonBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudPistonData state = new CloudPistonData();
        super(type, chunk, position, state);
        this.persistenceState = state;
    }

    @Override
    protected CloudPistonData data() {
        return this.persistenceState;
    }

    @Override
    public boolean isSticky() {
        return data().isSticky();
    }

    public void setSticky(boolean sticky) {
        if (data().isSticky() != sticky) {
            data().setSticky(sticky);
            this.changed();
        }
    }

    @Override
    public boolean isExtended() {
        return data().getState() == EXTENDING || data().getState() == EXTENDED;
    }

    public float getProgress() {
        return data().getProgress();
    }

    public float getLastProgress() {
        return data().getLastProgress();
    }

    public void setExtended(boolean extended) {
        byte state = extended ? EXTENDED : RETRACTED;
        float progress = extended ? 1 : 0;
        if (data().getState() == state && data().getNewState() == state && data().getProgress() == progress) {
            return;
        }

        data().setState(state);
        data().setNewState(state);
        data().setProgress(progress);
        data().setLastProgress(progress);
        data().getAttachedBlocks().clear();
        this.changed();
    }

    public void startExtending(List<Vector3i> attached) {
        data().setState(EXTENDING);
        data().setNewState(EXTENDING);
        data().setProgress(0);
        data().setLastProgress(0);
        data().setAttachedBlocks(flatten(attached));
        this.changed();
    }

    private void changed() {
        data().setMovable(data().getState() == RETRACTED);
        this.setDirty();
        this.queueClientUpdate();
    }

    public static NbtMap retractingClientTag(boolean sticky, List<Vector3i> attached) {
        CloudPistonData data = new CloudPistonData();
        data.setState(RETRACTING);
        data.setNewState(RETRACTING);
        data.setProgress(1);
        data.setLastProgress(1);
        data.setSticky(sticky);
        data.setAttachedBlocks(flatten(attached));
        NbtMapBuilder tag = NbtMap.builder();
        tag.putString("id", CloudBlockEntityRegistry.get().getPersistentId(BlockEntityTypes.PISTON));
        tag.putAll(ClientNbtWriter.write(ServerNbt.MAPPER, data));
        tag.putBoolean("isMovable", false);
        return tag.build();
    }

    private static List<Integer> flatten(List<Vector3i> positions) {
        List<Integer> flattened = new ArrayList<>(positions.size() * 3);
        for (Vector3i position : positions) {
            flattened.add(position.getX());
            flattened.add(position.getY());
            flattened.add(position.getZ());
        }
        return flattened;
    }

    @Override
    public boolean isSpawnable() {
        return true;
    }

    @Override
    protected void saveCustomClient(NbtMapBuilder tag) {
        tag.putBoolean("isMovable", data().isMovable());
    }
}
