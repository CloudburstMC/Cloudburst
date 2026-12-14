package org.cloudburstmc.api.block.bed;

import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.Objects;

/**
 * The default outcome of a bed interaction before plugin overrides.
 * A problem prevents both sleeping and setting respawn, even when an individual rule permits them.
 *
 * @param canSleep     the sleeping rule outcome
 * @param canSetSpawn  the respawn rule outcome
 * @param problem      the blocking problem, or {@code null} when absent
 * @param errorMessage the default failure message, or {@code null} for no message
 */
public record BedEnterAction(BedRuleResult canSleep, BedRuleResult canSetSpawn, @Nullable BedEnterProblem problem, @Nullable Component errorMessage) {
    public BedEnterAction {
        Objects.requireNonNull(canSleep, "canSleep");
        Objects.requireNonNull(canSetSpawn, "canSetSpawn");
    }
}
