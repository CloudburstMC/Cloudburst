package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.blockentity.data.CloudBeaconData;
import org.cloudburstmc.server.network.NetworkUtils;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BeaconPersistenceTest {

    private static final Vector3i POSITION = Vector3i.from(10, 64, -5);

    private static NbtMap beaconTag() {
        return NbtMap.builder()
                .putString("id", "Beacon")
                .putInt("x", 10)
                .putInt("y", 64)
                .putInt("z", -5)
                .putBoolean("isMovable", true)
                .putString("CustomName", "Beacon")
                .putInt("primary", NetworkUtils.effectToNetwork(EffectTypes.SPEED))
                .putInt("secondary", NetworkUtils.effectToNetwork(EffectTypes.REGENERATION))
                .putInt("Mystery", 7)
                .build();
    }

    @Test
    void roundTripPreservesKeysAndTypes() {
        BeaconBlockEntity entity = (BeaconBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.BEACON, POSITION);
        NbtMap input = beaconTag();
        entity.loadAdditionalData(input);

        assertEquals(EffectTypes.SPEED, entity.getPrimaryEffect());
        assertEquals(EffectTypes.REGENERATION, entity.getSecondaryEffect());

        assertEquals(input, entity.getServerTag());
        NbtMap client = entity.getClientTag();
        assertEquals(Set.of("id", "Levels", "Primary", "Secondary"), client.keySet());
        assertEquals(input.getInt("primary"), client.getInt("Primary"));
        assertEquals(input.getInt("secondary"), client.getInt("Secondary"));
    }

    @Test
    void effectlessBeaconWritesEmptyEffectSlots() {
        BeaconBlockEntity entity = (BeaconBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.BEACON, POSITION);
        entity.loadAdditionalData(NbtMap.builder()
                .putString("id", "Beacon")
                .putInt("x", 10)
                .putInt("y", 64)
                .putInt("z", -5)
                .build());

        assertNull(entity.getPrimaryEffect());
        assertNull(entity.getSecondaryEffect());

        assertEquals(Set.of("id", "x", "y", "z", "isMovable", "primary", "secondary"), entity.getServerTag().keySet());
        assertEquals(Set.of("id", "Levels", "Primary", "Secondary"), entity.getClientTag().keySet());
    }

    @Test
    void importedZeroEffectIdsClearBothSlots() {
        BeaconBlockEntity entity = (BeaconBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.BEACON, POSITION);
        entity.loadAdditionalData(beaconTag());
        NbtMapBuilder imported = beaconTag().toBuilder();
        imported.putInt("primary", 0);
        imported.putInt("secondary", 0);
        entity.loadAdditionalData(imported.build());

        assertNull(entity.getPrimaryEffect());
        assertNull(entity.getSecondaryEffect());

        NbtMap saved = entity.getServerTag();
        assertEquals(0, saved.getInt("primary", -1));
        assertEquals(0, saved.getInt("secondary", -1));
        assertFalse(saved.containsKey("Primary"));
        assertFalse(saved.containsKey("Secondary"));

        NbtMap client = entity.getClientTag();
        assertEquals(0, client.getInt("Primary", -1));
        assertEquals(0, client.getInt("Secondary", -1));
    }

    @Test
    void oldUppercaseEffectsAreNotLoadedOrSaved() {
        BeaconBlockEntity entity = (BeaconBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.BEACON, POSITION);
        entity.loadAdditionalData(NbtMap.builder()
                .putInt("Primary", NetworkUtils.effectToNetwork(EffectTypes.SPEED))
                .putInt("Secondary", NetworkUtils.effectToNetwork(EffectTypes.REGENERATION))
                .build());

        assertNull(entity.getPrimaryEffect());
        assertNull(entity.getSecondaryEffect());

        NbtMap saved = entity.getServerTag();
        assertFalse(saved.containsKey("Primary"));
        assertFalse(saved.containsKey("Secondary"));
        assertEquals(0, saved.getInt("primary", -1));
        assertEquals(0, saved.getInt("secondary", -1));
    }

    @Test
    void beaconBlockEntityKeepsNoDuplicateState() {
        DtoStateChecks.assertKeepsNoDuplicateState(BeaconBlockEntity.class, CloudBeaconData.class);
        Set<String> fields = new HashSet<>();
        for (Field field : BeaconBlockEntity.class.getDeclaredFields()) {
            fields.add(field.getName());
        }
        assertFalse(fields.contains("primaryEffect"),
                "BeaconBlockEntity keeps primaryEffect; state must live in CloudBeaconData only");
        assertFalse(fields.contains("secondaryEffect"),
                "BeaconBlockEntity keeps secondaryEffect; state must live in CloudBeaconData only");
    }

    @Test
    void beaconUnknownEffectIdLoadFails() {
        BeaconBlockEntity entity = (BeaconBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.BEACON, POSITION);
        NbtMap tag = NbtMap.builder()
                .putString("id", "Beacon")
                .putInt("x", 10)
                .putInt("y", 64)
                .putInt("z", -5)
                .putInt("primary", 99)
                .build();

        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                () -> entity.loadAdditionalData(tag));
        assertEquals("Unknown network effect ID: 99", failure.getMessage());
    }
}
