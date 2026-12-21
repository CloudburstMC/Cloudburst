package org.cloudburstmc.server.network;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class VisualEffectsTest {

    @Test
    void emitsEachVisualOnceWithItsOriginalEntityAndPosition() throws Exception {
        VisualEffects effects = new VisualEffects();
        Entity actor = InterfaceProxy.create(Entity.class);
        Level level = InterfaceProxy.create(Level.class);
        Vector3f position = Vector3f.from(10, 20, 30);
        List<String> observed = new ArrayList<>();
        VisualEffects.Observer observer =
                new VisualEffects.Observer() {
                    @Override
                    public void animation(Entity entity, String animation) {
                        assertSame(actor, entity);
                        observed.add(animation);
                    }

                    @Override
                    public void criticalHit(Entity entity) {
                        assertSame(actor, entity);
                        observed.add("critical");
                    }

                    @Override
                    public void explosion(Level source, Vector3f center) {
                        assertSame(level, source);
                        assertEquals(position, center);
                        observed.add("explosion");
                    }
                };

        try (AutoCloseable registration = effects.subscribe(observer)) {
            effects.animation(actor, "attack");
            effects.criticalHit(actor);
            effects.explosion(level, position);
        }
        effects.animation(actor, "detached");

        assertEquals(List.of("attack", "critical", "explosion"), observed);
    }

    @Test
    void closingARegistrationTwiceDoesNotRemoveAnotherSubscription() throws Exception {
        VisualEffects effects = new VisualEffects();
        List<String> observed = new ArrayList<>();
        VisualEffects.Observer observer =
                new VisualEffects.Observer() {
                    @Override
                    public void animation(Entity entity, String animation) {
                        observed.add(animation);
                    }
                };
        AutoCloseable first = effects.subscribe(observer);
        try (AutoCloseable second = effects.subscribe(observer)) {
            first.close();
            first.close();
            effects.animation(InterfaceProxy.create(Entity.class), "active");
            assertEquals(List.of("active"), observed);
        }
        effects.animation(InterfaceProxy.create(Entity.class), "detached");
        assertEquals(List.of("active"), observed);
    }
}
