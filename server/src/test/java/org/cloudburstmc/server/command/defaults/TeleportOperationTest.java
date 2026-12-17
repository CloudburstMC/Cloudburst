package org.cloudburstmc.server.command.defaults;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.entity.TeleportCause;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class TeleportOperationTest {

    @Test
    void successfulEntityTeleportReportsNamesAfterMoving() {
        List<String> order = new ArrayList<>();
        Origin origin = new Origin(true, order);
        Location destination = Location.from(Vector3f.from(4, 5, 6), InterfaceProxy.create(Level.class));
        AtomicReference<String> targetName = new AtomicReference<>("Destination");
        Entity target = InterfaceProxy.create(Entity.class, (_, method, _) -> switch (method.getName()) {
            case "getLocation" -> { order.add("destination"); yield destination; }
            case "getName" -> { order.add("targetName"); yield targetName.get(); }
            default -> throw new AssertionError(method);
        });
        origin.renameOnTeleport = true;
        List<Component> messages = new ArrayList<>();

        new TeleportOperation.ToEntity(target).execute(origin.entity, console(), message -> {
            order.add("broadcast");
            messages.add(message);
            targetName.set("AfterBroadcast");
        });

        assertSame(destination, origin.destination);
        assertEquals(TeleportCause.COMMAND, origin.cause);
        assertEquals(List.of(Component.translatable("commands.tp.success", Component.text("Moved"),
                Component.text("Destination"))), messages);
        assertEquals(List.of(Component.translatable("commands.tp.successVictim", Component.text("AfterBroadcast"))),
                origin.messages);
        assertEquals(List.of("destination", "teleport", "name", "targetName", "broadcast", "targetName", "victim"), order);
    }

    @Test
    void selfAndNonplayerOriginsDoNotReceiveVictimMessages() {
        Origin self = new Origin(true, new ArrayList<>());
        Origin nonplayer = new Origin(false, new ArrayList<>());
        Entity target = InterfaceProxy.create(Entity.class, Map.of("getLocation",
                Location.from(Vector3f.ZERO, InterfaceProxy.create(Level.class)), "getName", "Target"));
        List<Component> feedback = new ArrayList<>();

        new TeleportOperation.ToEntity(target).execute(self.entity, (Player) self.entity, feedback::add);
        new TeleportOperation.ToEntity(target).execute(nonplayer.entity, console(), feedback::add);

        assertEquals(2, feedback.size());
        assertTrue(self.messages.isEmpty());
        assertTrue(nonplayer.messages.isEmpty());
    }

    @Test
    void coordinatesPreserveOriginRotationAndUseTheCommandSourcesLevel() {
        Origin origin = new Origin(false, new ArrayList<>());
        Level level = InterfaceProxy.create(Level.class);
        Vector3f point = Vector3f.from(10, 70, -4);

        new TeleportOperation.ToCoordinates(point, null, null, source(level))
                .execute(origin.entity, console(), _ -> {});

        assertEquals(point, origin.destination.getPosition());
        assertEquals(32, origin.destination.getYaw());
        assertEquals(16, origin.destination.getPitch());
        assertSame(level, origin.destination.getLevel());
        assertEquals(TeleportCause.COMMAND, origin.cause);
    }

    @Test
    void explicitAndPartialRotationOverridesRemainIndependent() {
        Level level = InterfaceProxy.create(Level.class);
        Origin both = new Origin(false, new ArrayList<>());
        Origin yawOnly = new Origin(false, new ArrayList<>());
        Origin pitchOnly = new Origin(false, new ArrayList<>());

        new TeleportOperation.ToCoordinates(Vector3f.ZERO, 91f, -20f, source(level)).execute(both.entity, console(), _ -> {});
        new TeleportOperation.ToCoordinates(Vector3f.ZERO, 91f, null, source(level)).execute(yawOnly.entity, console(), _ -> {});
        new TeleportOperation.ToCoordinates(Vector3f.ZERO, null, -20f, source(level))
                .execute(pitchOnly.entity, console(), _ -> {});

        assertEquals(91, both.destination.getYaw());
        assertEquals(-20, both.destination.getPitch());
        assertEquals(91, yawOnly.destination.getYaw());
        assertEquals(16, yawOnly.destination.getPitch());
        assertEquals(32, pitchOnly.destination.getYaw());
        assertEquals(-20, pitchOnly.destination.getPitch());
    }

    @Test
    void successfulCoordinatesReportRoundedValuesThenNotifyVictim() {
        List<String> order = new ArrayList<>();
        Origin origin = new Origin(true, order);
        Vector3f point = Vector3f.from(1.234f, -2.666f, 3.009f);
        List<Component> feedback = new ArrayList<>();

        new TeleportOperation.ToCoordinates(point, null, null, source(InterfaceProxy.create(Level.class)))
                .execute(origin.entity, console(), message -> { order.add("broadcast"); feedback.add(message); });

        assertEquals(List.of(Component.translatable("commands.tp.success.coordinates", Component.text("Origin"),
                Component.text("1.23"), Component.text("-2.67"), Component.text("3.01"))), feedback);
        assertEquals(List.of(Component.translatable("commands.tp.successVictim", Component.text(point.toString()))),
                origin.messages);
        assertEquals(List.of("yaw", "pitch", "teleport", "name", "broadcast", "victim"), order);
    }

    @Test
    void entityDestinationIsReadForEachExecutionRatherThanCapturedEarly() {
        Origin origin = new Origin(false, new ArrayList<>());
        Location first = Location.from(Vector3f.ZERO, InterfaceProxy.create(Level.class));
        Location second = Location.from(Vector3f.ONE, InterfaceProxy.create(Level.class));
        AtomicReference<Location> destination = new AtomicReference<>(first);
        Entity target = InterfaceProxy.create(Entity.class, (_, method, _) -> switch (method.getName()) {
            case "getLocation" -> destination.get();
            case "getName" -> "Target";
            default -> throw new AssertionError(method);
        });
        TeleportOperation operation = new TeleportOperation.ToEntity(target);
        operation.execute(origin.entity, console(), _ -> {});
        assertSame(first, origin.destination);
        destination.set(second);
        operation.execute(origin.entity, console(), _ -> {});
        assertSame(second, origin.destination);
    }

    @Test
    void rejectedCrossWorldTeleportOnlyReportsFailureToTheSender() {
        Origin origin = new Origin(true, new ArrayList<>());
        origin.teleportResult = false;
        Level destinationLevel = InterfaceProxy.create(Level.class);
        Location destination = Location.from(Vector3f.from(4, 70, 6), destinationLevel);
        Entity target = InterfaceProxy.create(Entity.class, Map.of("getLocation", destination, "getName", "Target"));
        List<Component> failures = new ArrayList<>();
        CommandSender sender = InterfaceProxy.create(CommandSender.class, (_, method, arguments) -> {
            assertEquals("sendMessage", method.getName());
            failures.add((Component) arguments[0]);
            return null;
        });

        boolean moved = new TeleportOperation.ToEntity(target).execute(origin.entity, sender,
                _ -> fail("A rejected teleport must not broadcast success"));

        assertFalse(moved);
        assertSame(destinationLevel, origin.destination.getLevel());
        assertEquals(List.of(Component.translatable("cloudburst.command.teleport.failed", Component.text("Origin"))), failures);
        assertTrue(origin.messages.isEmpty());
    }

    @Test
    void rejectedCoordinateTeleportDoesNotTellTheVictimItSucceeded() {
        Origin origin = new Origin(true, new ArrayList<>());
        origin.teleportResult = false;

        boolean moved = new TeleportOperation.ToCoordinates(Vector3f.ONE, null, null,
                source(InterfaceProxy.create(Level.class))).execute(origin.entity, console(),
                _ -> fail("A rejected teleport must not broadcast success"));

        assertFalse(moved);
        assertTrue(origin.messages.isEmpty());
    }

    @Test
    void sourceLevelIsReadAfterOriginRotationAndRefreshedBetweenTargets() {
        List<String> order = new ArrayList<>();
        Level first = InterfaceProxy.create(Level.class);
        Level second = InterfaceProxy.create(Level.class);
        AtomicReference<Level> level = new AtomicReference<>(first);
        CommandSourceStack source = InterfaceProxy.create(CommandSourceStack.class, (_, method, _) -> {
            assertEquals("level", method.getName());
            order.add("level");
            return level.get();
        });
        Origin origin = new Origin(false, order);
        TeleportOperation operation = new TeleportOperation.ToCoordinates(Vector3f.ZERO, 1f, 2f, source);

        operation.execute(origin.entity, console(), _ -> { order.add("broadcast"); level.set(second); });
        assertSame(first, origin.destination.getLevel());
        operation.execute(origin.entity, console(), _ -> order.add("broadcast"));
        assertSame(second, origin.destination.getLevel());
        assertEquals(List.of("yaw", "pitch", "level", "teleport", "name", "broadcast",
                "yaw", "pitch", "level", "teleport", "name", "broadcast"), order);
    }

    private static CommandSender console() {
        return InterfaceProxy.create(CommandSender.class);
    }

    private static CommandSourceStack source(Level level) {
        return InterfaceProxy.create(CommandSourceStack.class, Map.of("level", level));
    }

    private static final class Origin {

        private final Entity entity;
        private final List<Component> messages = new ArrayList<>();
        private Location destination;
        private TeleportCause cause;
        private String name = "Origin";
        private boolean renameOnTeleport;
        private boolean teleportResult = true;

        private Origin(boolean player, List<String> order) {
            Class<? extends Entity> type = player ? Player.class : Entity.class;
            this.entity = InterfaceProxy.create(type, (_, method, arguments) -> switch (method.getName()) {
                case "getName" -> { order.add("name"); yield this.name; }
                case "getYaw" -> { order.add("yaw"); yield 32f; }
                case "getPitch" -> { order.add("pitch"); yield 16f; }
                case "teleport" -> {
                    order.add("teleport");
                    this.destination = (Location) arguments[0];
                    this.cause = (TeleportCause) arguments[1];
                    if (this.renameOnTeleport) {
                        this.name = "Moved";
                    }

                    yield this.teleportResult;
                }
                case "sendMessage" -> { order.add("victim"); this.messages.add((Component) arguments[0]); yield null; }
                default -> throw new AssertionError(method);
            });
        }
    }
}
