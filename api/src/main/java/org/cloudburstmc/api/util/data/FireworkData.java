package org.cloudburstmc.api.util.data;

import java.util.List;

import static java.util.Objects.requireNonNull;

/**
 * The explosions and flight duration of a firework rocket.
 */
public record FireworkData(List<Explosion> explosions, byte flightLevel) {
    public FireworkData {
        explosions = List.copyOf(explosions);
    }

    /**
     * One firework burst: its colors, fade colors, flicker and trail, shape and firework star color.
     */
    public record Explosion(List<DyeColor> colors, List<DyeColor> fades, boolean flicker, boolean trail,
                            Shape shape, int customColor) {
        public Explosion {
            colors = List.copyOf(colors);
            fades = List.copyOf(fades);
            requireNonNull(shape, "shape");
        }
    }

    public enum Shape {
        SMALL_BALL(0), LARGE_BALL(1), STAR_SHAPED(2), CREEPER_SHAPED(3), BURST(4);

        private final byte networkId;

        Shape(int networkId) {
            this.networkId = (byte) networkId;
        }

        public byte networkId() {
            return this.networkId;
        }

        public static Shape fromNetworkId(int id) {
            return switch (id) {
                case 0 -> SMALL_BALL;
                case 1 -> LARGE_BALL;
                case 2 -> STAR_SHAPED;
                case 3 -> CREEPER_SHAPED;
                case 4 -> BURST;
                default -> throw new ArrayIndexOutOfBoundsException(id);
            };
        }
    }
}
