package org.cloudburstmc.server.command.defaults;

import java.util.Optional;

/**
 * A change the xp command makes to a player's experience.
 */
public sealed interface ExperienceChange {

    Feedback apply(Target target);

    static Optional<ExperienceChange> parseLevels(String token) {
        if (token.isEmpty()) {
            return Optional.empty();
        }

        char suffix = token.charAt(token.length() - 1);
        if (suffix != 'l' && suffix != 'L') {
            return Optional.empty();
        }

        try {
            return Optional.of(new Levels(Integer.parseInt(token.substring(0, token.length() - 1))));
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    interface Target {

        int level();

        void setLevel(int level);

        void reset();

        void givePoints(int points);
    }

    record Feedback(String key, long amount) {
    }

    record Points(int amount) implements ExperienceChange {

        public Points {
            if (amount < 0) {
                throw new IllegalArgumentException("XP point grants must be non-negative");
            }
        }

        @Override
        public Feedback apply(Target target) {
            target.givePoints(this.amount);
            return new Feedback("commands.xp.success", this.amount);
        }
    }

    record Levels(int amount) implements ExperienceChange {

        private static final int MAXIMUM_COMMAND_LEVEL = 24791;

        @Override
        public Feedback apply(Target target) {
            long requested = (long) target.level() + this.amount;
            if (requested >= 0) {
                target.setLevel((int) Math.min(MAXIMUM_COMMAND_LEVEL, requested));
            } else {
                target.reset();
            }

            String key = this.amount > 0 ? "commands.xp.success.levels" : "commands.xp.success.negative.levels";
            return new Feedback(key, Math.abs((long) this.amount));
        }
    }
}
