package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EntityTransformEventTest {

    @Test
    void preservesReplacementOrderAndReasonWithoutExposingTheInputList() {
        Entity original = InterfaceProxy.create(Entity.class);
        Entity first = InterfaceProxy.create(Entity.class);
        Entity second = InterfaceProxy.create(Entity.class);
        List<Entity> replacements = new ArrayList<>(List.of(first, second));
        EntityTransformEvent event = new EntityTransformEvent(original, replacements, EntityTransformReason.SPLIT);

        replacements.clear();

        assertSame(original, event.getEntity());
        assertSame(first, event.getTransformedEntity());
        assertEquals(List.of(first, second), event.getTransformedEntities());
        assertSame(EntityTransformReason.SPLIT, event.getTransformReason());
        assertThrows(UnsupportedOperationException.class, () -> event.getTransformedEntities().clear());
    }

    @Test
    void rejectsTransformationsWithoutAReplacement() {
        Entity original = InterfaceProxy.create(Entity.class);

        assertThrows(IllegalArgumentException.class,
                () -> new EntityTransformEvent(original, List.of(), EntityTransformReason.UNKNOWN));
    }
}
