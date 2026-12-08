package org.cloudburstmc.server.entity;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.InteractionEntity;
import org.cloudburstmc.api.entity.InteractionEntityDefinition;
import org.cloudburstmc.api.entity.damage.DamageSource;
import org.cloudburstmc.api.entity.damage.DamageTypes;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InteractionEntityTest {

    private static final Identifier GUIDE = Identifier.parse("christmas:plot_guide");

    @Test
    void rejectsInvalidIdentifiersAndHitboxes() {
        assertThrows(IllegalArgumentException.class,
                () -> new InteractionEntityDefinition(Identifier.parse("minecraft:guide"), 1, 2));
        assertThrows(IllegalArgumentException.class,
                () -> new InteractionEntityDefinition(Identifier.parse("christmas:PlotGuide"), 1, 2));
        assertThrows(IllegalArgumentException.class, () -> new InteractionEntityDefinition(GUIDE, 0, 2));
        assertThrows(IllegalArgumentException.class, () -> new InteractionEntityDefinition(GUIDE, Float.NaN, 2));
        assertThrows(IllegalArgumentException.class, () -> new InteractionEntityDefinition(GUIDE, 1, 65));
    }

    @Test
    void usesDefinitionDimensionsAndDoesNotParticipateInCombat() {
        InteractionEntityDefinition definition = new InteractionEntityDefinition(GUIDE, 1, 2);
        CloudInteractionEntity entity = create(definition);

        assertSame(definition, entity.getDefinition());
        assertEquals(1f, entity.getWidth());
        assertEquals(1f, entity.getLength());
        assertEquals(2f, entity.getHeight());
        assertFalse(entity.canCollide());
        assertFalse(entity.setMotion(Vector3f.from(0, 1, 0)));
        assertFalse(entity.damage(1, DamageSource.of(DamageTypes.FALL)));
    }

    @Test
    void onlySavesEntitiesThatOptIntoPersistence() {
        assertFalse(create(new InteractionEntityDefinition(GUIDE, 1, 2)).shouldSave());
        assertTrue(create(new InteractionEntityDefinition(GUIDE, 1, 2, true)).shouldSave());
    }

    private static CloudInteractionEntity create(InteractionEntityDefinition definition) {
        EntityType<InteractionEntity> type = EntityType.from(definition.id(), InteractionEntity.class);
        Level level = InterfaceProxy.create(Level.class);
        return new CloudInteractionEntity(type, Location.from(Vector3f.ZERO, level), definition);
    }
}
