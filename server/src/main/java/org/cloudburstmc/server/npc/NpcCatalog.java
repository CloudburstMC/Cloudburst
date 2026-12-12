package org.cloudburstmc.server.npc;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.server.ServerJson;

import java.util.List;
import java.util.stream.IntStream;

@UtilityClass
public class NpcCatalog {

    // Picker order is independent of the skin's variant ID.
    private static final List<Skin> SKINS = IntStream.of(
            0, 1, 2, 3, 4, 5, 6, 7, 8, 9,
            10, 11, 12, 13, 14, 15, 16, 17, 18, 19,
            25, 26, 27, 28, 29, 30, 31, 32, 33, 34,
            20, 21, 22, 23, 24, 35, 36, 37, 38, 39,
            40, 41, 42, 43, 44, 50, 51, 52, 53, 54,
            45, 46, 47, 48, 49, 55, 56, 57, 58, 59
    ).mapToObj(Skin::new).toList();

    private static final NpcData DEFINITION = new NpcData(
            new Offsets(List.of(1.7, 1.7, 1.7), List.of(0, 20, 0)),
            new Offsets(List.of(1.75, 1.75, 1.75), List.of(-7, 50, 0)),
            SKINS);

    private static final String DATA = ServerJson.MAPPER.writeValueAsString(DEFINITION);

    public static String data() {
        return DATA;
    }

    public static boolean isUnknownSkin(int skin) {
        for (Skin entry : SKINS) {
            if (entry.variant() == skin) {
                return false;
            }
        }

        return true;
    }

    private record NpcData(
            @JsonProperty("picker_offsets") Offsets pickerOffsets,
            @JsonProperty("portrait_offsets") Offsets portraitOffsets,
            @JsonProperty("skin_list") List<Skin> skinList
    ) {}

    private record Offsets(List<Double> scale, List<Integer> translate) {}

    private record Skin(int variant) {}
}
