package org.cloudburstmc.server.command.defaults;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExperienceChangeTest {

    @Test
    void pointsGrantDoesNotReadOrReplaceLevels() {
        RecordingTarget target = new RecordingTarget(12);
        ExperienceChange.Feedback feedback = new ExperienceChange.Points(Integer.MAX_VALUE).apply(target);

        assertEquals(List.of("points:2147483647"), target.calls);
        assertEquals(12, target.level);
        assertEquals(new ExperienceChange.Feedback("commands.xp.success", Integer.MAX_VALUE), feedback);
    }

    @Test
    void zeroPointsStillInvokesTheGrantAndNegativePointsAreRejected() {
        RecordingTarget target = new RecordingTarget(12);
        assertEquals(0, new ExperienceChange.Points(0).apply(target).amount());
        assertEquals(List.of("points:0"), target.calls);
        assertThrows(IllegalArgumentException.class, () -> new ExperienceChange.Points(-1));
    }

    @Test
    void positiveLevelsCapWithoutOverflowingTheRequestedSum() {
        RecordingTarget target = new RecordingTarget(Integer.MAX_VALUE);
        ExperienceChange.Feedback feedback = new ExperienceChange.Levels(Integer.MAX_VALUE).apply(target);

        assertEquals(List.of("read", "set:24791"), target.calls);
        assertEquals(24791, target.level);
        assertEquals(new ExperienceChange.Feedback("commands.xp.success.levels", Integer.MAX_VALUE), feedback);
    }

    @Test
    void zeroLevelChangeStillAppliesTheCommandCapAndUsesTheExistingNegativeMessage() {
        RecordingTarget target = new RecordingTarget(25000);
        ExperienceChange.Feedback feedback = new ExperienceChange.Levels(0).apply(target);

        assertEquals(24791, target.level);
        assertEquals(new ExperienceChange.Feedback("commands.xp.success.negative.levels", 0), feedback);
        assertEquals(0.75f, target.progress);
    }

    @Test
    void exactlyZeroLevelsPreservesProgressWhileBelowZeroResetsAllExperience() {
        RecordingTarget exact = new RecordingTarget(5);
        RecordingTarget below = new RecordingTarget(5);

        new ExperienceChange.Levels(-5).apply(exact);
        new ExperienceChange.Levels(-6).apply(below);

        assertEquals(List.of("read", "set:0"), exact.calls);
        assertEquals(0.75f, exact.progress);
        assertEquals(List.of("read", "reset"), below.calls);
        assertEquals(0, below.level);
        assertEquals(0, below.progress);
    }

    @Test
    void minimumSignedLevelAmountHasPositiveLongMagnitudeInFeedback() {
        RecordingTarget target = new RecordingTarget(1);
        ExperienceChange.Feedback feedback = new ExperienceChange.Levels(Integer.MIN_VALUE).apply(target);

        assertEquals(List.of("read", "reset"), target.calls);
        assertEquals(new ExperienceChange.Feedback("commands.xp.success.negative.levels", 2147483648L), feedback);
    }

    @Test
    void parsesBothSuffixCasesAndAllSignedIntegerBoundaries() {
        assertEquals(new ExperienceChange.Levels(12), ExperienceChange.parseLevels("12l").orElseThrow());
        assertEquals(new ExperienceChange.Levels(12), ExperienceChange.parseLevels("+12L").orElseThrow());
        assertEquals(new ExperienceChange.Levels(-12), ExperienceChange.parseLevels("-12L").orElseThrow());
        assertEquals(new ExperienceChange.Levels(0), ExperienceChange.parseLevels("0l").orElseThrow());
        assertEquals(new ExperienceChange.Levels(Integer.MAX_VALUE), ExperienceChange.parseLevels("2147483647L").orElseThrow());
        assertEquals(new ExperienceChange.Levels(Integer.MIN_VALUE), ExperienceChange.parseLevels("-2147483648l").orElseThrow());
    }

    @Test
    void rejectsMissingSuffixFractionWhitespaceAndIntegerOverflow() {
        for (String value : List.of("", "l", "12", "12ll", "1.0L", " 1L", "1 L", "1L ", "2147483648L", "-2147483649l")) {
            assertTrue(ExperienceChange.parseLevels(value).isEmpty(), value);
        }
    }

    private static final class RecordingTarget implements ExperienceChange.Target {

        private final List<String> calls = new ArrayList<>();
        private int level;
        private float progress = 0.75f;

        private RecordingTarget(int level) {
            this.level = level;
        }

        @Override
        public int level() {
            this.calls.add("read");
            return this.level;
        }

        @Override
        public void setLevel(int level) {
            this.calls.add("set:" + level);
            this.level = level;
        }

        @Override
        public void reset() {
            this.calls.add("reset");
            this.level = 0;
            this.progress = 0;
        }

        @Override
        public void givePoints(int points) {
            this.calls.add("points:" + points);
        }
    }
}
