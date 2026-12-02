package org.cloudburstmc.server.configuration;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonCreator;
import lombok.*;
import org.cloudburstmc.server.configuration.validation.SettingConstraint;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.Map;

/**
 * Level-scoped settings resolved from shared defaults and a level's overrides.
 */
@Getter
@EqualsAndHashCode
@ToString
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY,
        getterVisibility = JsonAutoDetect.Visibility.NONE, isGetterVisibility = JsonAutoDetect.Visibility.NONE)
@JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
public class LevelConfiguration {

    @Builder.Default
    private Level level = new Level();

    @Builder.Default
    private ChunkTicking chunkTicking = ChunkTicking.defaults();

    @Builder.Default
    private ChunkSending chunkSending = ChunkSending.defaults();

    @Builder.Default
    private SpawnLimits spawnLimits = SpawnLimits.defaults();

    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public record ChunkTicking(
            @SettingConstraint(min = 0) int perTick,
            boolean clearTickList,
            boolean lightUpdates) {
        public static ChunkTicking defaults() {
            return new ChunkTicking(40, false, false);
        }

        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static ChunkTicking read(Map<String, Object> values) {
            return RecordSettings.decode(ChunkTicking.class, values, defaults(), false);
        }
    }

    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public record ChunkSending(
            @SettingConstraint(min = 0, minInclusive = false) int perTick,
            @SettingConstraint(min = 0, minInclusive = false) int spawnThreshold,
            boolean cacheChunks) {
        public static ChunkSending defaults() {
            return new ChunkSending(4, 56, false);
        }

        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static ChunkSending read(Map<String, Object> values) {
            return RecordSettings.decode(ChunkSending.class, values, defaults(), false);
        }
    }

    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public record SpawnLimits(
            @SettingConstraint(min = 0) int monsters,
            @SettingConstraint(min = 0) int animals,
            @SettingConstraint(min = 0) int waterAnimals,
            @SettingConstraint(min = 0) int ambient) {
        public static SpawnLimits defaults() {
            return new SpawnLimits(70, 15, 5, 15);
        }

        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static SpawnLimits read(Map<String, Object> values) {
            return RecordSettings.decode(SpawnLimits.class, values, defaults(), false);
        }
    }

    @Getter
    @EqualsAndHashCode
    @ToString
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonAutoDetect(
            fieldVisibility = JsonAutoDetect.Visibility.ANY,
            getterVisibility = JsonAutoDetect.Visibility.NONE,
            isGetterVisibility = JsonAutoDetect.Visibility.NONE)
    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public static class Level {

        // Maximum number of scheduled block ticks executed per game tick.
        // Capping this prevents TPS spikes during redstone storms while ensuring
        // delayed ticks still fire; they just carry over to the next tick.
        @Builder.Default
        @SettingConstraint(min = 0, minInclusive = false)
        private int maxBlockTicks = 65536;

        // Maximum number of scheduled liquid ticks executed per game tick.
        @Builder.Default
        @SettingConstraint(min = 0, minInclusive = false)
        private int maxLiquidTicks = 65536;

        // Tick delay for water when lava is horizontally adjacent.
        @Builder.Default
        @SettingConstraint(min = 0, minInclusive = false)
        private int waterOverLavaFlowSpeed = 5;

        // Maximum number of chained neighbor-update callbacks that may fire
        // from a single block-change event before the chain is cut and a
        // warning is logged. Prevents infinite or runaway update loops from
        // overflowing the call stack. Set to -1 to disable the cap.
        @Builder.Default
        @SettingConstraint(min = -1)
        private int maxChainedNeighborUpdates = 1_000_000;
    }
}
