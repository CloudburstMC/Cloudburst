package org.cloudburstmc.server.nbt.serializer;

import org.cloudburstmc.api.player.skin.Skin;
import org.cloudburstmc.api.player.skin.data.ImageData;
import org.cloudburstmc.api.player.skin.data.PersonaPiece;
import org.cloudburstmc.api.player.skin.data.PersonaPieceTint;
import org.cloudburstmc.api.player.skin.data.SkinAnimation;
import org.cloudburstmc.nbt.NbtMap;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkinNbtTest {

    @Test
    void skinStoragePreservesTheResourcePatchAndCompleteAppearance() {
        Skin original = skin();
        original.getAnimations()
                .add(new SkinAnimation(new ImageData(64, 64, new byte[64 * 64 * 4]), 1, 5, 1));
        original.getPersonaPieces()
                .add(
                        new PersonaPiece(
                                "piece",
                                "persona_hair",
                                "00000000-0000-0000-0000-000000000001",
                                false,
                                "00000000-0000-0000-0000-000000000002"));
        original.getTintColors()
                .add(new PersonaPieceTint("persona_hair", List.of("#112233", "#445566")));
        Skin restored = SkinNbt.fromNbt(SkinNbt.toNbt(original));

        assertEquals(original.getSkinResourcePatch(), restored.getSkinResourcePatch());
        assertEquals(original.getFullSkinId(), restored.getFullSkinId());
        assertEquals(original.getSkinId(), restored.getSkinId());
        assertEquals(original.getSkinColor(), restored.getSkinColor());
        assertEquals(original.getArmSize(), restored.getArmSize());
        assertEquals(1, restored.getAnimations().size());
        assertEquals(original.getAnimations().getFirst(), restored.getAnimations().getFirst());
        assertEquals(original.getPersonaPieces(), restored.getPersonaPieces());
        assertEquals(original.getTintColors(), restored.getTintColors());
        assertEquals(original.getGeometryData(), restored.getGeometryData());
        assertEquals(
                original.getGeometryDataEngineVersion(), restored.getGeometryDataEngineVersion());
        assertEquals(original.getProfileHash(), restored.getProfileHash());
        assertEquals(original.getCapeData(), restored.getCapeData());
        assertEquals(original.getSkinData(), restored.getSkinData());
    }

    @Test
    void stringResourcePatchesRemainReadableAlongsideStoredByteArrays() {
        Skin original = skin();
        NbtMap tag =
                SkinNbt.toNbt(original).toBuilder()
                        .putString("SkinResourcePatch", original.getSkinResourcePatch())
                        .build();
        assertEquals(original.getSkinResourcePatch(), SkinNbt.fromNbt(tag).getSkinResourcePatch());
    }

    private static Skin skin() {
        Skin skin = new Skin("full-skin-id");
        skin.setSkinId("Standard_Custom");
        skin.setSkinResourcePatch(Skin.GEOMETRY_CUSTOM_SLIM);
        skin.setSkinData(new ImageData(64, 64, new byte[64 * 64 * 4]));
        skin.setCapeId("cape");
        skin.setCapeData(new ImageData(64, 32, new byte[64 * 32 * 4]));
        skin.setGeometryData("{}");
        skin.setGeometryDataEngineVersion("1.26.70");
        skin.setAnimationData("");
        skin.setSkinColor("#112233");
        skin.setArmSize("slim");
        skin.setProfileHash("profile");
        return skin;
    }
}
