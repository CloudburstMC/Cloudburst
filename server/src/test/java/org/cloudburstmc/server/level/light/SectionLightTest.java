package org.cloudburstmc.server.level.light;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SectionLightTest {

    @Test
    void uniformSectionsReadTheirLevelEverywhere() {
        SectionLight light = new SectionLight(15);

        assertEquals(15, light.get(0));
        assertEquals(15, light.get(4095));
        assertTrue(light.isUniform(15));
        assertFalse(light.isUniform(0));
    }

    @Test
    void writingTheUniformLevelChangesNothing() {
        SectionLight light = new SectionLight(7);

        light.set(100, 7);

        assertTrue(light.isUniform(7));
    }

    @Test
    void writesKeepTheOtherNibbleOfTheirByte() {
        SectionLight light = new SectionLight(3);

        light.set(10, 12);
        light.set(11, 5);

        assertEquals(12, light.get(10));
        assertEquals(5, light.get(11));
        assertEquals(3, light.get(9));
        assertEquals(3, light.get(12));
        assertFalse(light.isUniform(3));
    }

    @Test
    void fillMakesTheSectionUniformAgain() {
        SectionLight light = new SectionLight(0);
        light.set(0, 9);

        light.fill(4);

        assertTrue(light.isUniform(4));
        assertEquals(4, light.get(0));
    }

    @Test
    void copiesAreIndependent() {
        SectionLight light = new SectionLight(0);
        light.set(5, 8);

        SectionLight copy = light.copy();
        copy.set(5, 2);
        light.set(6, 1);

        assertEquals(8, light.get(5));
        assertEquals(2, copy.get(5));
        assertEquals(0, copy.get(6));
    }

    @Test
    void levelsOutsideTheRangeAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new SectionLight(16));
        assertThrows(IllegalArgumentException.class, () -> new SectionLight(0).fill(-1));
    }
}
