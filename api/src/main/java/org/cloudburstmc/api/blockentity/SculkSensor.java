package org.cloudburstmc.api.blockentity;

/**
 * A sculk sensor that turns detected vibrations into a redstone signal.
 */
public interface SculkSensor extends BlockEntity {

    /**
     * Returns the frequency of the last vibration the sensor detected. Comparators read it while
     * the sensor is active.
     *
     * @return the frequency from {@code 1} to {@code 15}, or {@code 0} when none was detected
     */
    int getLastVibrationFrequency();

    /**
     * Returns the redstone signal the sensor outputs while active, which falls with the distance
     * of the vibration it detected.
     *
     * @return the signal from {@code 0} to {@code 15}
     */
    int getPower();

    /**
     * Sets the frequency of the last vibration the sensor detected.
     *
     * @param lastVibrationFrequency the frequency from {@code 0} to {@code 15}
     * @throws IllegalArgumentException if the frequency is outside that range
     */
    void setLastVibrationFrequency(int lastVibrationFrequency);

    /**
     * Returns the radius in blocks within which the sensor hears vibrations.
     *
     * @return the listener range
     */
    int getListenerRange();

    /**
     * Sets the radius in blocks within which the sensor hears vibrations.
     *
     * @param range the listener range
     * @throws IllegalArgumentException if the range is not positive
     */
    void setListenerRange(int range);
}
