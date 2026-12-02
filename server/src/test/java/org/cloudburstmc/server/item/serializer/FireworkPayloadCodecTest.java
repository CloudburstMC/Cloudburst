package org.cloudburstmc.server.item.serializer;

import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemStackBuilder;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.api.util.data.FireworkData;
import org.cloudburstmc.api.util.data.FireworkData.Explosion;
import org.cloudburstmc.api.util.data.FireworkData.Shape;
import org.cloudburstmc.nbt.NbtList;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class FireworkPayloadCodecTest {

    @BeforeAll
    static void initializeItemComponents() {
        PersistenceFixtures.entity(EntityTypes.FIREWORK_ROCKET);
    }

    @Test
    void everyShapeAndDyePaletteRoundTripsWithBedrockTagTypes() {
        List<DyeColor> palette = IntStream.range(0, 16).mapToObj(DyeColor::getByDyeData).toList();
        for (Shape shape : Shape.values()) {
            Explosion explosion = new Explosion(palette, List.of(DyeColor.BLUE, DyeColor.RED), true, true, shape, 42);
            NbtMap encoded = FireworkExplosionCodec.encode(explosion);
            assertArrayEquals(new byte[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15},
                    encoded.getByteArray("FireworkColor"));
            assertEquals(shape.networkId(), encoded.getByte("FireworkType"));
            assertInstanceOf(Byte.class, encoded.get("FireworkType"));
            assertInstanceOf(Byte.class, encoded.get("FireworkFlicker"));
            assertInstanceOf(Byte.class, encoded.get("FireworkTrail"));
            assertEquals(explosion, FireworkExplosionCodec.decode(encoded, 42));
        }
    }

    @Test
    void immutableRecordsSnapshotListsAndRejectNullValues() {
        List<DyeColor> colors = new ArrayList<>(List.of(DyeColor.RED));
        Explosion explosion = new Explosion(colors, List.of(), false, false, Shape.BURST, 0);
        List<Explosion> bursts = new ArrayList<>(List.of(explosion));
        FireworkData data = new FireworkData(bursts, (byte) 1);
        colors.clear();
        bursts.clear();
        assertEquals(List.of(DyeColor.RED), data.explosions().getFirst().colors());
        assertThrows(UnsupportedOperationException.class, () -> data.explosions().clear());
        assertThrows(UnsupportedOperationException.class, () -> explosion.colors().clear());
        assertThrows(NullPointerException.class, () -> new FireworkData(null, (byte) 1));
        assertThrows(NullPointerException.class, () -> new Explosion(List.of(), List.of(), false, false, null, 0));
    }

    @Test
    void unknownPropertiesAreIgnoredWhileUnknownShapeStillFails() {
        Explosion defaults = FireworkExplosionCodec.decode(NbtMap.builder().putString("unknown", "kept-out").build(), 0);
        assertEquals(Shape.SMALL_BALL, defaults.shape());
        assertEquals(List.of(), defaults.colors());
        assertEquals(List.of(), defaults.fades());
        assertFalse(defaults.flicker());
        assertFalse(defaults.trail());
        for (byte shape : new byte[]{-1, 5, 127}) {
            assertThrows(ArrayIndexOutOfBoundsException.class, () ->
                    FireworkExplosionCodec.decode(NbtMap.builder().putByte("FireworkType", shape).build(), 0));
        }

        assertTrue(FireworkExplosionCodec.decode(NbtMap.builder().putByte("FireworkFlicker", (byte) -1).build(), 0).flicker());
    }

    @Test
    void absentRocketPayloadWritesDefaultFlightAndTypedEmptyExplosionList() {
        NbtMap encoded = FireworkRocketSerializer.serializeFireworks(null);
        assertEquals(1, encoded.getByte("Flight"));
        assertInstanceOf(Byte.class, encoded.get("Flight"));
        assertEquals(List.of(), encoded.getList("Explosions", NbtType.COMPOUND));
        assertEquals(NbtType.COMPOUND, ((NbtList<?>) encoded.get("Explosions")).getType());
    }

    @Test
    void rocketAndStarUseSameExplosionSchemaAndStarKeepsCustomColor() {
        Explosion first = new Explosion(List.of(DyeColor.RED), List.of(DyeColor.BLUE), true, false, Shape.STAR_SHAPED, 0x123456);
        Explosion second = new Explosion(List.of(DyeColor.WHITE), List.of(), false, true, Shape.BURST, 0);
        FireworkData payload = new FireworkData(List.of(first, second), (byte) 2);
        ItemStack rocket = ItemStack.builder(ItemTypes.FIREWORK_ROCKET)
                .setData(ItemDataComponents.FIREWORK_DATA, payload)
                .build();
        ItemStack star = ItemStack.builder(ItemTypes.FIREWORK_STAR).setData(ItemDataComponents.FIREWORK_DATA, payload).build();
        NbtMapBuilder rocketTag = NbtMap.builder();
        NbtMapBuilder starTag = NbtMap.builder();
        FireworkRocketSerializer rockets = new FireworkRocketSerializer();
        FireworkStarSerializer stars = new FireworkStarSerializer();
        rockets.serialize(rocket, rocketTag);
        stars.serialize(star, starTag);
        NbtMap savedRocket = rocketTag.build();
        NbtMap savedStar = starTag.build();
        assertEquals(savedRocket.getCompound("Fireworks").getList("Explosions", NbtType.COMPOUND).getFirst(),
                savedStar.getCompound("FireworksItem"));
        assertEquals(0x123456, savedStar.getInt("customColor"));

        ItemStackBuilder restoredRocket = ItemStack.builder(ItemTypes.FIREWORK_ROCKET);
        ItemStackBuilder restoredStar = ItemStack.builder(ItemTypes.FIREWORK_STAR);
        rockets.deserialize(ItemTypes.FIREWORK_ROCKET.getId(), (short) 0, restoredRocket, savedRocket);
        stars.deserialize(ItemTypes.FIREWORK_STAR.getId(), (short) 0, restoredStar, savedStar);
        FireworkData restored = restoredRocket.build().get(ItemDataComponents.FIREWORK_DATA);
        assertEquals(2, restored.flightLevel());
        assertEquals(2, restored.explosions().size());
        assertEquals(0, restored.explosions().getFirst().customColor());
        FireworkData restoredSingle = restoredStar.build().get(ItemDataComponents.FIREWORK_DATA);
        assertEquals((byte) 0, restoredSingle.flightLevel());
        assertEquals(List.of(first), restoredSingle.explosions());
    }

    @Test
    void missingAndEmptyCompoundsDoNotSynthesizeItemComponents() {
        for (NbtMap source : List.of(NbtMap.EMPTY,
                NbtMap.builder().putCompound("Fireworks", NbtMap.EMPTY).putCompound("FireworksItem", NbtMap.EMPTY).build())) {
            ItemStackBuilder rocket = ItemStack.builder(ItemTypes.FIREWORK_ROCKET);
            ItemStackBuilder star = ItemStack.builder(ItemTypes.FIREWORK_STAR);
            new FireworkRocketSerializer().deserialize(ItemTypes.FIREWORK_ROCKET.getId(), (short) 0, rocket, source);
            new FireworkStarSerializer().deserialize(ItemTypes.FIREWORK_STAR.getId(), (short) 0, star, source);
            assertNull(rocket.build().get(ItemDataComponents.FIREWORK_DATA));
            assertNull(star.build().get(ItemDataComponents.FIREWORK_DATA));
        }
    }
}
