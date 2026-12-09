package org.cloudburstmc.server.registry;

import org.cloudburstmc.api.entity.*;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.registry.RegistryException;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.entity.EntityFactory;
import org.cloudburstmc.server.registry.component.CloudComponentMap;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.cloudburstmc.server.testutil.TestEntities.TestCreatureEntity;
import org.cloudburstmc.server.testutil.TestLevels;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CloudEntityRegistryTest {

    private CloudEntityRegistry registry;

    @BeforeEach
    void createRegistry() throws ReflectiveOperationException {
        PersistenceFixtures.ensureInitialized();
        Constructor<CloudEntityRegistry> constructor = CloudEntityRegistry.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        this.registry = constructor.newInstance();
    }

    @Test
    void duplicateTypesCannotReplaceTheirFactoryOrConsumeAnotherRuntimeId() {
        EntityType<TestCreatureEntity> first = type("first");
        IllegalStateException factoryBoundary = new IllegalStateException("original factory");
        this.registry.registerEntityType(first, (_, _) -> {
            throw factoryBoundary;
        });
        int runtimeId = this.registry.getRuntimeType(first);

        assertThrows(RegistryException.class, () -> this.registry.registerEntityType(first, TestCreatureEntity::new));

        EntityType<TestCreatureEntity> next = type("next");
        this.registry.registerEntityType(next, TestCreatureEntity::new);
        assertSame(first, this.registry.get(first.getId()).orElseThrow());
        assertEquals(runtimeId, this.registry.getRuntimeType(first));
        assertEquals(runtimeId + 1, this.registry.getRuntimeType(next));

        this.registry.close();
        assertSame(factoryBoundary, assertThrows(IllegalStateException.class, () -> this.registry.create(first, location())));
    }

    @Test
    void differentTypeObjectsCannotShareAnIdentifier() {
        EntityType<TestCreatureEntity> first = type("duplicate");
        EntityType<TestCreatureEntity> duplicate = type("duplicate");
        this.registry.registerEntityType(first, TestCreatureEntity::new);

        assertThrows(RegistryException.class, () -> this.registry.registerEntityType(duplicate, TestCreatureEntity::new));

        assertSame(first, this.registry.get(first.getId()).orElseThrow());
        assertEquals(-1, this.registry.getRuntimeType(duplicate));
        assertThrows(RegistryException.class, () -> this.registry.configure(duplicate));
    }

    @Test
    void customEntitiesAreAdvertisedOnceInRuntimeIdOrder() {
        EntityType<InteractionEntity> firstType = this.registry.registerInteraction(
                new InteractionEntityDefinition(Identifier.parse("test:first"), 1, 2));
        EntityType<InteractionEntity> secondType = this.registry.registerInteraction(
                new InteractionEntityDefinition(Identifier.parse("test:second"), 1, 2));

        this.registry.close();
        List<NbtMap> definitions = this.registry.getEntityIdentifiersPalette().getList("idlist", NbtType.COMPOUND);
        List<NbtMap> custom = definitions.stream().filter(entry -> entry.getString("id").startsWith("test:")).toList();

        assertEquals(List.of("test:first", "test:second"), custom.stream().map(entry -> entry.getString("id")).toList());
        assertEquals(this.registry.getRuntimeType(firstType), custom.getFirst().getInt("rid"));
        assertEquals(this.registry.getRuntimeType(secondType), custom.getLast().getInt("rid"));
        int lastVanillaId = definitions.stream().filter(entry -> !entry.getString("id").startsWith("test:"))
                .mapToInt(entry -> entry.getInt("rid")).max().orElseThrow();
        assertTrue(this.registry.getRuntimeType(firstType) > lastVanillaId);
        assertFalse(custom.getFirst().getBoolean("hasSpawnEgg"));
        assertTrue(custom.getFirst().getBoolean("summonable"));
    }

    @Test
    void creationAndPaletteReadsRequireClosedRegistration() {
        assertThrows(IllegalStateException.class, this.registry::getEntityIdentifiersPalette);
        assertThrows(IllegalStateException.class, () -> this.registry.create(EntityTypes.COW, location()));
    }

    @Test
    void closingFreezesConfigurationAndRejectsFurtherRegistrations() {
        CloudComponentMap components = this.registry.configure(EntityTypes.COW);
        this.registry.close();

        assertThrows(IllegalStateException.class, () -> this.registry.registerEntityType(type("late"), TestCreatureEntity::new));
        assertThrows(IllegalStateException.class, () -> this.registry.configure(EntityTypes.COW));
        assertThrows(IllegalStateException.class, () -> components.set(EntityComponents.CAN_FREEZE, _ -> false));
    }

    @Test
    void closingTwiceKeepsThePublishedPalette() {
        this.registry.close();
        NbtMap palette = this.registry.getEntityIdentifiersPalette();

        this.registry.close();

        assertSame(palette, this.registry.getEntityIdentifiersPalette());
    }

    @Test
    void creationInvokesTheRegisteredFactoryDirectly() {
        EntityType<TestCreatureEntity> type = type("factory");
        IllegalStateException boundary = new IllegalStateException("factory boundary");
        this.registry.registerEntityType(type, (_, _) -> {
            throw boundary;
        });
        this.registry.close();

        assertSame(boundary, assertThrows(IllegalStateException.class, () -> this.registry.create(type, location())));
    }

    @Test
    void factoriesCannotReturnEntitiesOutsideTheServerImplementation() {
        EntityType<Entity> type = EntityType.from("test:invalid_factory", Entity.class);
        EntityFactory<Entity> factory = (_, _) -> InterfaceProxy.create(Entity.class);
        this.registry.registerEntityType(type, factory);
        this.registry.close();

        assertThrows(RegistryException.class, () -> this.registry.create(type, location()));
    }

    private static EntityType<TestCreatureEntity> type(String name) {
        return EntityType.from("test:" + name, TestCreatureEntity.class);
    }

    private static Location location() {
        return Location.from(Vector3f.ZERO, TestLevels.overworld());
    }
}
