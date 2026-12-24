package org.cloudburstmc.api.block;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.trait.IntegerBlockTrait;

import java.util.List;
import java.util.Objects;

/**
 * Describes the stages a crop grows through and how quickly it reaches them.
 *
 * @param ageTrait      the trait holding the crop's age
 * @param ages          the age of each stage, in ascending order
 * @param matureState   the state replacing the crop at its last stage, or {@code null} to keep the crop's block type
 * @param chance        the chance from {@code 0} to {@code 1} that a random tick may grow the crop
 * @param dependsOnSoil whether soil, moisture and crowding also affect growth
 * @param minimumLight  the light level needed to grow, from {@code 0} to {@code 15}
 * @param fertilizer    the effect of fertilizer, or {@code null} when it has none
 */
public record CropGrowth(IntegerBlockTrait ageTrait, List<Integer> ages, @Nullable BlockState matureState, float chance, boolean dependsOnSoil, int minimumLight, @Nullable Fertilizer fertilizer) {

    /**
     * @throws IllegalArgumentException if there are no ages, they do not ascend, or the chance or light is out of range
     */
    public CropGrowth {
        Objects.requireNonNull(ageTrait, "ageTrait");
        ages = List.copyOf(ages);
        if (ages.isEmpty()) {
            throw new IllegalArgumentException("A crop needs at least one age");
        }

        for (int stage = 1; stage < ages.size(); stage++) {
            if (ages.get(stage) <= ages.get(stage - 1)) {
                throw new IllegalArgumentException("Crop ages must ascend");
            }
        }

        if (!(chance >= 0 && chance <= 1)) {
            throw new IllegalArgumentException("Growth chance must be between 0 and 1");
        }

        if (minimumLight < 0 || minimumLight > 15) {
            throw new IllegalArgumentException("Minimum light must be between 0 and 15");
        }
    }

    /**
     * Gets the stage a crop has reached. An age between two stages counts as the earlier one.
     *
     * @param state the crop's state
     * @return the stage, starting at {@code 0}
     */
    public int getStage(BlockState state) {
        int age = state.ensureTrait(this.ageTrait);
        int stage = 0;
        while (stage + 1 < this.ages.size() && this.ages.get(stage + 1) <= age) {
            stage++;
        }
        return stage;
    }

    /**
     * Gets the stage at which a crop stops growing.
     *
     * @return the last stage
     */
    public int getLastStage() {
        return this.matureState == null ? this.ages.size() - 1 : this.ages.size();
    }

    /**
     * Checks whether a crop has stopped growing.
     *
     * @param state the crop's state
     * @return {@code true} at the last stage
     */
    public boolean isMature(BlockState state) {
        return this.getStage(state) == this.getLastStage();
    }

    /**
     * Gets a crop's state at another stage. Other traits are kept unless it becomes the mature state.
     *
     * @param state the crop's state
     * @param stage the stage from {@code 0} to {@link #getLastStage()}
     * @return the state at that stage
     */
    public BlockState withStage(BlockState state, int stage) {
        return stage == this.ages.size() && this.matureState != null ? this.matureState : state.withTrait(this.ageTrait, (int) this.ages.get(stage));
    }

    /**
     * Describes how far one use of fertilizer grows a crop.
     *
     * @param chance        the chance from {@code 0} to {@code 1} that the crop grows
     * @param minimumStages the fewest stages added when it grows
     * @param maximumStages the most stages added when it grows
     */
    public record Fertilizer(float chance, int minimumStages, int maximumStages) {

        /**
         * @throws IllegalArgumentException if the chance is out of range or the stages are not positive and ordered
         */
        public Fertilizer {
            if (!(chance >= 0 && chance <= 1)) {
                throw new IllegalArgumentException("Fertilizer chance must be between 0 and 1");
            }

            if (minimumStages < 1 || maximumStages < minimumStages) {
                throw new IllegalArgumentException("Fertilizer stages must satisfy 1 <= minimum <= maximum");
            }
        }
    }
}
