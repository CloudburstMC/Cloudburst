package org.cloudburstmc.api.form;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CustomFormResponseTest {

    @Test
    void accessorsReturnValuesOfTheExpectedType() {
        CustomFormResponse response = new CustomFormResponse(List.of("Alex", false, 0, 0.0f));
        assertEquals("Alex", response.input(0));
        assertFalse(response.toggle(1));
        assertEquals(0, response.selection(2));
        assertEquals(0.0f, response.slider(3));
    }

    @Test
    void presentationElementsRejectAllTypedAccessors() {
        CustomFormResponse response = new CustomFormResponse(Arrays.asList(null, null, null));
        for (int index = 0; index < response.values().size(); index++) {
            int element = index;
            assertThrows(IllegalArgumentException.class, () -> response.input(element));
            assertThrows(IllegalArgumentException.class, () -> response.toggle(element));
            assertThrows(IllegalArgumentException.class, () -> response.selection(element));
            assertThrows(IllegalArgumentException.class, () -> response.slider(element));
        }
        assertEquals("Expected Boolean response at element 0",
                assertThrows(IllegalArgumentException.class, () -> response.toggle(0)).getMessage());
    }

    @Test
    void mismatchedAccessorsRejectValuesWithoutCoercion() {
        CustomFormResponse response = new CustomFormResponse(List.of("Alex", true, 1, 2.5f));
        assertThrows(IllegalArgumentException.class, () -> response.input(1));
        assertThrows(IllegalArgumentException.class, () -> response.toggle(0));
        assertThrows(IllegalArgumentException.class, () -> response.selection(3));
        assertThrows(IllegalArgumentException.class, () -> response.slider(2));
    }

    @Test
    void indexesOutsideTheResponseRemainInvalid() {
        CustomFormResponse response = new CustomFormResponse(List.of("Alex"));
        assertThrows(IndexOutOfBoundsException.class, () -> response.input(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> response.selection(1));
    }
}
