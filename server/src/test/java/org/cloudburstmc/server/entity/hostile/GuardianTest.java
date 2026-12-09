package org.cloudburstmc.server.entity.hostile;

import org.cloudburstmc.api.entity.EntityComponents;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GuardianTest {

    @Test
    void guardiansUseSixBaseAttackDamage() {
        EntityGuardian guardian = (EntityGuardian) PersistenceFixtures.entity(EntityTypes.GUARDIAN);

        assertEquals(6f, CloudEntityRegistry.get().requireComponent(guardian.getType(),
                EntityComponents.GET_ATTACK_DAMAGE).execute(guardian));
    }

    @Test
    void elderGuardiansUseEightBaseAttackDamage() {
        EntityElderGuardian guardian = (EntityElderGuardian) PersistenceFixtures.entity(EntityTypes.ELDER_GUARDIAN);

        assertEquals(8f, CloudEntityRegistry.get().requireComponent(guardian.getType(),
                EntityComponents.GET_ATTACK_DAMAGE).execute(guardian));
    }
}
