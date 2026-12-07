package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.blockentity.SignText;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.blockentity.data.CloudSignData;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SignPersistenceTest {

    private static final Vector3i POSITION = Vector3i.from(10, 64, -5);

    private static NbtMap side(String text, String owner, int color, boolean ignoreLighting) {
        return NbtMap.builder()
                .putString("Text", text)
                .putString("FilteredText", "")
                .putString("TextOwner", owner)
                .putInt("SignTextColor", color)
                .putBoolean("IgnoreLighting", ignoreLighting)
                .putBoolean("HideGlowOutline", false)
                .putBoolean("PersistFormatting", true)
                .build();
    }

    private static NbtMap signTag() {
        return NbtMap.builder()
                .putString("id", "Sign")
                .putInt("x", 10)
                .putInt("y", 64)
                .putInt("z", -5)
                .putBoolean("isMovable", true)
                .putString("CustomName", "Sign")
                .putCompound("FrontText", side("one\ntwo\nthree\nfour", "Steve", 0xFFFF0000, true))
                .putCompound("BackText", side("back", "", 0xFF000000, false))
                .putBoolean("IsWaxed", true)
                .putInt("BlockEntityVersion", 0)
                .putInt("Mystery", 7)
                .build();
    }

    private static SignBlockEntity load(NbtMap tag) {
        SignBlockEntity entity = (SignBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.SIGN, POSITION);
        entity.loadAdditionalData(tag);
        return entity;
    }

    @Test
    void roundTripPreservesKeysAndTypes() {
        NbtMap input = signTag();
        SignBlockEntity entity = load(input);

        SignText front = entity.getText(true);
        assertArrayEquals(new String[]{"one", "two", "three", "four"}, front.lines());
        assertEquals("Steve", front.owner());
        assertEquals(0xFFFF0000, front.color());
        assertTrue(front.ignoreLighting());
        assertEquals("back", entity.getText(false).text());
        assertTrue(entity.isWaxed());

        NbtMap saved = entity.getServerTag();
        Set<String> expectedKeys = new HashSet<>(input.keySet());
        expectedKeys.addAll(Set.of("id", "x", "y", "z"));
        assertEquals(expectedKeys, saved.keySet());
        for (String key : input.keySet()) {
            assertEquals(input.get(key), saved.get(key), "value of " + key);
            assertEquals(NbtType.byClass(input.get(key).getClass()),
                    NbtType.byClass(saved.get(key).getClass()), "type of " + key);
        }

        NbtMap client = entity.getClientTag();
        assertEquals(Set.of("id", "FrontText", "BackText", "IsWaxed", "BlockEntityVersion", "LockedForEditingBy"),
                client.keySet());
        for (String key : Set.of("FrontText", "BackText", "IsWaxed", "BlockEntityVersion")) {
            assertEquals(input.get(key), client.get(key), "client value of " + key);
        }
        assertEquals(-1L, client.getLong("LockedForEditingBy"));
    }

    @Test
    void defaultSignWritesBlankSides() {
        SignBlockEntity entity = load(NbtMap.builder()
                .putString("id", "Sign")
                .putInt("x", 10)
                .putInt("y", 64)
                .putInt("z", -5)
                .build());

        NbtMap saved = entity.getServerTag();
        assertEquals(Set.of("id", "x", "y", "z", "isMovable", "FrontText", "BackText", "IsWaxed", "BlockEntityVersion"),
                saved.keySet());
        NbtMap blank = side("", "", 0xFF000000, false);
        assertEquals(blank, saved.getCompound("FrontText"));
        assertEquals(blank, saved.getCompound("BackText"));
        assertEquals(SignText.EMPTY, entity.getText(true));
    }

    @Test
    void editingLockIsNotSaved() {
        SignBlockEntity entity = load(NbtMap.builder()
                .putString("id", "Sign")
                .putInt("x", 10)
                .putInt("y", 64)
                .putInt("z", -5)
                .putLong("LockedForEditingBy", 5L)
                .build());

        assertFalse(entity.getServerTag().containsKey("LockedForEditingBy"));
        assertEquals(-1L, entity.getClientTag().getLong("LockedForEditingBy"));
    }

    @Test
    void setTextWritesOneSide() {
        SignBlockEntity entity = load(signTag());
        entity.setText(false, SignText.EMPTY.withLines("a", "b").withOwner("Alex"));

        NbtMap saved = entity.getServerTag();
        assertEquals("a\nb", saved.getCompound("BackText").getString("Text"));
        assertEquals("Alex", saved.getCompound("BackText").getString("TextOwner"));
        assertEquals(signTag().getCompound("FrontText"), saved.getCompound("FrontText"));
    }

    @Test
    void signBlockEntityKeepsNoDuplicateState() {
        DtoStateChecks.assertKeepsNoDuplicateState(SignBlockEntity.class, CloudSignData.class);
    }
}
