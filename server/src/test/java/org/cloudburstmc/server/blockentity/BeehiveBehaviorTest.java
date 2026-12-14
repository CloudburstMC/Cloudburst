package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.passive.Bee;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.entity.passive.EntityBee;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BeehiveBehaviorTest {

    private static final Vector3i POSITION = Vector3i.from(2008, 90, 2008);
    private CloudLevel level;
    private BeehiveBlockEntity hive;

    @BeforeEach
    void placeHive() {
        this.level = HeadlessServer.level();
        this.level.getChunk(POSITION);
        this.level.setBlockState(POSITION, BlockStates.BEE_NEST.withTrait(BlockTraits.DIRECTION, Direction.SOUTH));
        this.level.setBlockState(POSITION.add(0, 0, 1), BlockStates.AIR);
        this.hive = assertInstanceOf(BeehiveBlockEntity.class, this.level.getBlockEntity(POSITION));
    }

    @AfterEach
    void removeHiveAndBees() {
        if (this.hive != null) {
            this.hive.clearEntities();
        }
        if (this.level != null) {
            BoundingBox area = new BoundingBox(POSITION.sub(4, 4, 4), POSITION.add(4, 4, 4));
            for (Entity entity : this.level.getNearbyEntities(area, entity -> entity instanceof Bee)) {
                entity.close();
            }
            this.level.setBlockState(POSITION, BlockStates.AIR);
            this.level.setBlockState(POSITION.add(0, 0, 1), BlockStates.AIR);
            this.level.setBlockState(POSITION.sub(0, 1, 0), BlockStates.AIR);
        }
    }

    @Test
    void enteringStoresTheBeeBeforeRemovingItsLiveInstance() {
        EntityBee bee = this.bee();
        bee.setNectar(true);
        bee.setFlower(POSITION.add(3, 0, 0));
        assertTrue(bee.spawn());
        this.hive.addEntity(bee);

        assertTrue(bee.isClosed());
        assertEquals(1, this.hive.getEntityCount());
        assertEquals(POSITION.add(3, 0, 0), this.hive.getFlower());
        NbtMap occupant = this.hive.getServerTag().getList("Occupants", NbtType.COMPOUND).getFirst();
        assertEquals(2400, occupant.getInt("TicksLeftToStay"));
        assertTrue(occupant.getCompound("SaveData").getCompound("properties").getBoolean("minecraft:has_nectar"));
        assertFalse(occupant.getCompound("SaveData").containsKey("Pos"));
        assertFalse(occupant.getCompound("SaveData").containsKey("UniqueID"));
    }

    @Test
    void aFullHiveDoesNotRemoveAdditionalBees() {
        this.hive.setMaxEntities(1);
        EntityBee first = this.bee();
        assertTrue(first.spawn());
        this.hive.addEntity(first);
        EntityBee additional = this.bee();
        assertTrue(additional.spawn());
        this.hive.addEntity(additional);

        assertEquals(1, this.hive.getEntityCount());
        assertTrue(additional.isValid());
    }

    @Test
    void pluginsCanStoreAnInitializedBeeWithoutSpawningItFirst() {
        EntityBee bee = this.bee();
        assertFalse(bee.isValid());
        assertFalse(bee.isClosed());
        this.hive.addEntity(bee);
        assertTrue(bee.isClosed());
        assertEquals(1, this.hive.getEntityCount());
    }

    @Test
    void aBlockedExitRetainsOccupantsAndEmergencyReleaseCanLeaveThroughIt() {
        EntityBee bee = this.bee();
        assertTrue(bee.spawn());
        this.hive.addEntity(bee);
        this.level.setBlockState(POSITION.add(0, 0, 1), BlockStates.STONE);

        assertTrue(this.hive.releaseEntities().isEmpty());
        assertEquals(1, this.hive.getEntityCount());
        List<Bee> released = this.hive.release(this.hive.getBlockState(), BeeReleaseReason.EMERGENCY, false, null);
        assertEquals(1, released.size());
        assertEquals(0, this.hive.getEntityCount());
        assertTrue(released.getFirst().isValid());
        assertEquals(POSITION.getX() + 0.5f, released.getFirst().getPosition().getX());
        assertEquals(POSITION.getZ() + 0.5f, released.getFirst().getPosition().getZ());
    }

    @Test
    void departureAccountsForStoredAgeAndDeliversNectar() {
        EntityBee bee = this.bee();
        bee.setAge(-100);
        bee.setNectar(true);
        assertTrue(bee.spawn());
        this.hive.addEntity(bee);
        NbtMap tag = this.hive.getServerTag();
        NbtMap occupant = tag.getList("Occupants", NbtType.COMPOUND).getFirst().toBuilder()
                .putInt("Cloudburst.TicksInHive", 40).build();
        this.hive.loadAdditionalData(tag.toBuilder().putList("Occupants", NbtType.COMPOUND, List.of(occupant)).build());

        List<Bee> released = this.hive.release(this.hive.getBlockState(), BeeReleaseReason.HONEY_DELIVERED, true, null);
        assertEquals(1, released.size());
        assertEquals(-60, released.getFirst().getAge());
        assertFalse(released.getFirst().hasNectar());
        assertEquals(POSITION, released.getFirst().getHive());
        int honey = this.hive.getBlockState().ensureTrait(BlockTraits.HONEY_LEVEL);
        assertTrue(honey == 1 || honey == 2);
    }

    @Test
    void campfireSmokeReachesAHiveThroughOneBlockAboveTheCampfire() {
        this.level.setBlockState(POSITION.sub(0, 1, 0), BlockStates.STONE);
        this.level.setBlockState(POSITION.sub(0, 2, 0), BlockStates.CAMPFIRE);
        try {
            assertTrue(this.hive.isSedated());
            this.level.setBlockState(POSITION.sub(0, 2, 0), BlockStates.CAMPFIRE.withTrait(BlockTraits.IS_EXTINGUISHED, true));
            assertFalse(this.hive.isSedated());
        } finally {
            this.level.setBlockState(POSITION.sub(0, 2, 0), BlockStates.AIR);
        }
    }

    private EntityBee bee() {
        return (EntityBee) this.level.getServer().getEntityRegistry().create(EntityTypes.BEE,
                Location.from(Vector3f.from(POSITION.getX() + 0.5f, POSITION.getY() + 1, POSITION.getZ() + 0.5f), this.level));
    }
}
