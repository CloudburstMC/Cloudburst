package org.cloudburstmc.server.math;

import java.util.ArrayList;
import java.util.List;

/**
 * A value that repeats every period and moves between keyframes along an easing curve. The
 * last keyframe eases into the first keyframe of the next period.
 */
public class PeriodicKeyframeTrack {

    private final int periodTicks;
    private final List<Segment> segments;

    /**
     * Creates a track from its keyframes.
     *
     * @param keyframes   the keyframes in tick order, at least two
     * @param periodTicks the length of one period
     * @param easing      the easing between keyframes
     */
    public PeriodicKeyframeTrack(List<Keyframe> keyframes, int periodTicks, CubicBezierEasing easing) {
        if (keyframes.size() < 2) {
            throw new IllegalArgumentException("A periodic track needs at least two keyframes");
        }

        this.periodTicks = periodTicks;
        Keyframe first = keyframes.getFirst();
        Keyframe last = keyframes.getLast();
        List<Segment> segments = new ArrayList<>(keyframes.size() + 1);
        segments.add(new Segment(easing, last.value(), last.ticks() - periodTicks, first.value(), first.ticks()));
        for (int i = 0; i < keyframes.size() - 1; i++) {
            Keyframe from = keyframes.get(i);
            Keyframe to = keyframes.get(i + 1);
            segments.add(new Segment(easing, from.value(), from.ticks(), to.value(), to.ticks()));
        }

        segments.add(new Segment(easing, last.value(), last.ticks(), first.value(), first.ticks() + periodTicks));
        this.segments = List.copyOf(segments);
    }

    /**
     * Returns the value at a point in time.
     *
     * @param ticks the elapsed ticks of the clock driving the track
     * @return the value
     */
    public float sample(long ticks) {
        long sampleTicks = Math.floorMod(ticks, this.periodTicks);
        Segment segment = this.segmentAt(sampleTicks);
        if (sampleTicks <= segment.fromTicks()) {
            return segment.fromValue();
        }

        if (sampleTicks >= segment.toTicks()) {
            return segment.toValue();
        }

        float alpha = (float) (sampleTicks - segment.fromTicks()) / (segment.toTicks() - segment.fromTicks());
        float eased = segment.easing().apply(alpha);
        return segment.fromValue() + eased * (segment.toValue() - segment.fromValue());
    }

    private Segment segmentAt(long ticks) {
        for (Segment segment : this.segments) {
            if (ticks < segment.toTicks()) {
                return segment;
            }
        }

        return this.segments.getLast();
    }

    /**
     * A value at a tick within the period.
     *
     * @param ticks the tick within the period
     * @param value the value
     */
    public record Keyframe(int ticks, float value) {
    }

    private record Segment(CubicBezierEasing easing, float fromValue, int fromTicks, float toValue, int toTicks) {
    }
}
