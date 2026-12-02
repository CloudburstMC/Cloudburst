package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArgumentType;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.api.command.argument.resolver.EntitySelectorResolver;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.entity.PotionEffectCause;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.potion.EffectType;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.entity.CloudLivingEntity;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EffectCommandTest {

    @Test
    void emptyAndNonlivingSelectionsReturnBeforeLookingUpTheMissingEffectArgument() throws CommandSyntaxException {
        for (List<Entity> targets : List.of(List.<Entity>of(), List.of(InterfaceProxy.create(Entity.class)))) {
            List<Component> messages = new ArrayList<>();
            CommandContext<CommandSourceStack> context = context("effect @a", targets, messages);
            assertEquals(1, new EffectCommand().execute(context));
            assertTrue(messages.isEmpty());
        }
    }

    @Test
    void clearFiltersNonlivingTargetsAndReportsEveryCancelledMutationInSelectorOrder() throws CommandSyntaxException {
        RecordingLiving first = new RecordingLiving("First");
        RecordingLiving second = new RecordingLiving("Second");
        List<Component> messages = new ArrayList<>();

        assertEquals(1, new EffectCommand().execute(context("effect @a clear",
                List.of(first, InterfaceProxy.create(Entity.class), second), messages)));

        assertEquals(PotionEffectCause.COMMAND, first.cause);
        assertEquals(PotionEffectCause.COMMAND, second.cause);
        assertEquals(List.of(Component.translatable("commands.effect.success.removed.all", Component.text("First")),
                Component.translatable("commands.effect.success.removed.all", Component.text("Second"))), messages);
    }

    @Test
    void explicitZeroSecondsUsesRealRemovalAdapterAndRetainsSuccessForACancelledMutation() throws CommandSyntaxException {
        RecordingLiving target = new RecordingLiving("First");
        target.effects.put(EffectTypes.SPEED, new PotionEffect(EffectTypes.SPEED, 40, 0));
        List<Component> messages = new ArrayList<>();

        assertEquals(1, new EffectCommand().execute(context("effect @a speed 0", List.of(target), messages)));

        assertEquals(PotionEffectCause.COMMAND, target.cause);
        assertSame(EffectTypes.SPEED, target.removed);
        assertTrue(target.effects.containsKey(EffectTypes.SPEED));
        assertEquals(List.of(Component.translatable("commands.effect.success.removed", Component.text("minecraft:speed"),
                Component.text("First"))), messages);
    }

    @Test
    void productionAdapterPassesExactApplicationSourceAndCauseAndIgnoresFalseMutationResults() {
        RecordingLiving target = new RecordingLiving("First");
        EffectCommand.EntityTarget adapter = new EffectCommand.EntityTarget(target);
        PotionEffect effect = EffectCommand.commandEffect(EffectTypes.SPEED, 2, 3, false);
        Entity source = InterfaceProxy.create(Entity.class);

        EffectCommandAction.Feedback feedback = EffectCommandAction.forEffect(effect, source).execute(adapter);
        assertSame(effect, target.applied);
        assertSame(source, target.source);
        assertEquals(PotionEffectCause.COMMAND, target.cause);
        assertEquals(EffectCommandAction.Delivery.BROADCAST, feedback.delivery());
        assertEquals(Component.translatable("commands.effect.success", Component.text("speed"), Component.text(3),
                Component.text("First"), Component.text(2)), feedback.message());

        EffectCommandAction.forEffect(effect, null).execute(adapter);
        assertNull(target.source);
        assertEquals(PotionEffectCause.COMMAND, target.cause);
    }

    private static CommandContext<CommandSourceStack> context(String input, List<Entity> targets, List<Component> messages) {
        CommandArgumentType<?> selector = InterfaceProxy.create(CommandArgumentType.class, (_, method, arguments) -> {
            if (method.getName().equals("parse")) {
                StringReader reader = (StringReader) arguments[0];
                int start = reader.getCursor();
                while (reader.canRead() && reader.peek() != ' ') {
                    reader.skip();
                }

                assertEquals("@a", reader.getString().substring(start, reader.getCursor()));
                return (EntitySelectorResolver) _ -> targets;
            }

            throw new AssertionError("Unexpected selector access: " + method);
        });
        CommandArgumentType<?> effect = InterfaceProxy.create(CommandArgumentType.class, (_, method, arguments) -> {
            if (method.getName().equals("parse")) {
                StringReader reader = (StringReader) arguments[0];
                if (!reader.readUnquotedString().equals("speed")) {
                    throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument().createWithContext(reader);
                }

                return EffectTypes.SPEED;
            }

            throw new AssertionError("Unexpected effect access: " + method);
        });
        CommandArguments arguments = InterfaceProxy.create(CommandArguments.class,
                Map.of("entities", selector, "effect", effect));
        LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal("effect");
        new EffectCommand().configure(builder, "effect", arguments);
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        dispatcher.register(builder);

        CommandSender sender = InterfaceProxy.create(CommandSender.class, (_, method, values) -> {
            if (method.getName().equals("sendMessage") && values[0] instanceof Component message) {
                messages.add(message);
                return null;
            }

            throw new AssertionError("Unexpected sender access: " + method);
        });
        CommandSourceStack source = InterfaceProxy.create(CommandSourceStack.class, Map.of("sender", sender));
        ParseResults<CommandSourceStack> parsed = dispatcher.parse(input, source);
        assertFalse(parsed.getReader().canRead(), input);
        return parsed.getContext().build(input);
    }

    private static final class RecordingLiving extends CloudLivingEntity {

        private final String name;
        private final Map<EffectType, PotionEffect> effects = new HashMap<>();
        private PotionEffectCause cause;
        private EffectType removed;
        private PotionEffect applied;
        private Entity source;

        private RecordingLiving(String name) {
            super(EntityTypes.ZOMBIE, Location.from(Vector3f.ZERO, InterfaceProxy.create(Level.class)));
            this.name = name;
        }

        @Override
        public String getName() {
            return this.name;
        }

        @Override
        public boolean hasPotionEffect(EffectType type) {
            return this.effects.containsKey(type);
        }

        @Override
        public Map<EffectType, PotionEffect> getActivePotionEffects() {
            return Map.copyOf(this.effects);
        }

        @Override
        public boolean clearActivePotionEffects(PotionEffectCause cause) {
            this.cause = cause;
            return false;
        }

        @Override
        public boolean removePotionEffect(EffectType type, PotionEffectCause cause) {
            this.cause = cause;
            this.removed = type;
            return false;
        }

        @Override
        public boolean addPotionEffect(PotionEffect effect, Entity source, PotionEffectCause cause) {
            this.applied = effect;
            this.source = source;
            this.cause = cause;
            return false;
        }
    }
}
