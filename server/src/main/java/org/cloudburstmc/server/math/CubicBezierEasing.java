package org.cloudburstmc.server.math;

/**
 * An easing curve given by the two inner control points of a cubic Bezier curve from (0, 0) to
 * (1, 1).
 *
 * @param x1 the x coordinate of the first control point
 * @param y1 the y coordinate of the first control point
 * @param x2 the x coordinate of the second control point
 * @param y2 the y coordinate of the second control point
 */
public record CubicBezierEasing(float x1, float y1, float x2, float y2) {

    private static final int NEWTON_RAPHSON_ITERATIONS = 4;
    private static final float MAX_STEP = 0.25f;
    private static final float EPSILON = 1.0E-5f;

    /**
     * Creates a curve that is point-symmetric around its middle.
     *
     * @param x1 the x coordinate of the first control point
     * @param y1 the y coordinate of the first control point
     * @return the easing curve
     */
    public static CubicBezierEasing symmetric(float x1, float y1) {
        return new CubicBezierEasing(x1, y1, 1f - x1, 1f - y1);
    }

    /**
     * Maps a linear progress to the eased progress.
     *
     * @param x the linear progress from zero to one
     * @return the eased progress
     */
    public float apply(float x) {
        return sample(this.y1, this.y2, this.solveT(x));
    }

    private float solveT(float x) {
        float t = x;
        for (int i = 0; i < NEWTON_RAPHSON_ITERATIONS; i++) {
            float error = sample(this.x1, this.x2, t) - x;
            if (Math.abs(error) < EPSILON) {
                return t;
            }

            float gradient = sampleGradient(this.x1, this.x2, t);
            if (gradient < EPSILON) {
                break;
            }

            t -= Math.clamp(error / gradient, -MAX_STEP, MAX_STEP);
        }

        return this.solveTBisect(x, t);
    }

    private float solveTBisect(float x, float initialT) {
        float t0 = 0f;
        float t1 = 1f;
        float t;
        for (t = initialT; t0 < t1; t = (t1 + t0) / 2f) {
            float error = sample(this.x1, this.x2, t) - x;
            if (Math.abs(error) < EPSILON) {
                return t;
            }

            if (error < 0f) {
                t0 = t;
            } else {
                t1 = t;
            }
        }

        return t;
    }

    private static float sample(float v1, float v2, float t) {
        float a = 3f * v1 - 3f * v2 + 1f;
        float b = -6f * v1 + 3f * v2;
        float c = 3f * v1;
        return ((a * t + b) * t + c) * t;
    }

    private static float sampleGradient(float v1, float v2, float t) {
        float a = 3f * v1 - 3f * v2 + 1f;
        float b = -6f * v1 + 3f * v2;
        float c = 3f * v1;
        return (3f * a * t + 2f * b) * t + c;
    }
}
