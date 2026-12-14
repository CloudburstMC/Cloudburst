package org.cloudburstmc.server.blockentity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.blockentity.BeehiveState;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.entity.EntitySnapshot;
import org.cloudburstmc.api.entity.passive.Bee;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.blockentity.data.CloudBeehiveData;
import org.cloudburstmc.server.blockentity.data.StoredBeeData;
import org.cloudburstmc.server.entity.CloudEntitySnapshot;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

import java.util.ArrayList;
import java.util.List;

public class CloudBeehiveState extends CloudBlockEntityState implements BeehiveState {

    public CloudBeehiveState(BlockEntityType<?> type, NbtMap contents) {
        super(type, contents, new CloudBeehiveData());
    }

    @Override
    protected CloudBeehiveData data() {
        return (CloudBeehiveData) super.data();
    }

    @Override
    public int getEntityCount() {
        return this.data().getOccupants().size();
    }

    @Override
    public int getMaxEntities() {
        return this.data().getMaximum();
    }

    @Override
    public void setMaxEntities(int maximum) {
        if (maximum < 1) {
            throw new IllegalArgumentException("Hive capacity must be positive");
        }

        this.data().setMaximum(maximum);
    }

    @Override
    public @Nullable Vector3i getFlower() {
        return this.data().getFlower();
    }

    @Override
    public void setFlower(@Nullable Vector3i position) {
        this.data().setFlower(position);
    }

    @Override
    public List<EntitySnapshot> getEntities() {
        List<EntitySnapshot> entities = new ArrayList<>();

        for (StoredBeeData bee : this.data().getOccupants()) {
            String actor = bee.getActorIdentifier();
            String id = actor.endsWith("<>") ? actor.substring(0, actor.length() - 2) : actor;

            try {
                CloudEntityRegistry.get().get(Identifier.parse(id))
                        .filter(type -> Bee.class.isAssignableFrom(type.getEntityClass()))
                        .ifPresent(type -> entities.add(new CloudEntitySnapshot(type, bee.getEntityData())));
            } catch (IllegalArgumentException ignored) {
                // Unavailable occupants remain captured even when they cannot be exposed as entity snapshots.
            }
        }

        return List.copyOf(entities);
    }

    @Override
    public void addEntity(EntitySnapshot bee) {
        if (!(bee instanceof CloudEntitySnapshot snapshot) || !Bee.class.isAssignableFrom(bee.getType().getEntityClass())) {
            throw new IllegalArgumentException("Expected a captured bee");
        }

        if (this.getEntityCount() >= this.getMaxEntities()) {
            return;
        }

        StoredBeeData occupant = new StoredBeeData();
        NbtMap contents = snapshot.copyData();
        occupant.setActorIdentifier(bee.getType().getId() + "<>");
        occupant.setEntityData(contents);
        occupant.setTicksLeftToStay(contents.getCompound("properties").getBoolean("minecraft:has_nectar") ? 2400 : 600);
        this.data().getOccupants().add(occupant);
    }

    @Override
    public void clearEntities() {
        this.data().getOccupants().clear();
    }
}
