package org.cloudburstmc.server.configuration;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonCreator;
import lombok.*;
import org.cloudburstmc.server.configuration.validation.SettingConstraint;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.Map;
import java.util.Objects;

/**
 * Level-scoped settings resolved from shared defaults and a level's overrides.
 */
@Getter
@EqualsAndHashCode
@ToString
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonAutoDetect(
        fieldVisibility = JsonAutoDetect.Visibility.ANY,
        getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE
)
@JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
public class LevelConfiguration {

    @Builder.Default
    private Level level = new Level();

    @Builder.Default
    private ChunkTicking chunkTicking = ChunkTicking.defaults();

    @Builder.Default
    private ChunkSending chunkSending = ChunkSending.defaults();

    @Builder.Default
    private UnsupportedSettings unsupportedSettings = UnsupportedSettings.defaults();

    @Builder.Default
    private SpawnLimits spawnLimits = SpawnLimits.defaults();

    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public record ChunkTicking(@SettingConstraint(min = 0) int perTick, boolean clearTickList, boolean lightUpdates) {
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
            @SettingConstraint(min = 0, minInclusive = false) int arrivalChunks,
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

    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public record UnsupportedSettings(Ticking ticking) {

        public UnsupportedSettings {
            Objects.requireNonNull(ticking, "ticking");
        }

        public static UnsupportedSettings defaults() {
            return new UnsupportedSettings(new Ticking());
        }

        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static UnsupportedSettings read(Map<String, Ticking> values) {
            if (values.size() > 1 || !values.isEmpty() && !values.containsKey("ticking")) {
                throw new IllegalArgumentException("Unknown unsupported settings: " + values.keySet());
            }

            return values.containsKey("ticking") ? new UnsupportedSettings(values.get("ticking")) : defaults();
        }
    }

    @Getter
    @Setter
    @EqualsAndHashCode
    @ToString
    @JsonAutoDetect(
            fieldVisibility = JsonAutoDetect.Visibility.ANY,
            getterVisibility = JsonAutoDetect.Visibility.NONE,
            isGetterVisibility = JsonAutoDetect.Visibility.NONE
    )
    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public static class Ticking {

        private boolean chunks = true;
        private boolean blockEntities = true;
        private boolean dragonFight = true;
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
            isGetterVisibility = JsonAutoDetect.Visibility.NONE
    )
    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public static class Level {

        // Maximum scheduled block ticks per game tick. Remaining ticks stay queued.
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

        // Maximum neighbor updates in one chain. Set to -1 to disable the limit.
        @Builder.Default
        @SettingConstraint(min = -1)
        private int maxChainedNeighborUpdates = 1_000_000;
    }
}
