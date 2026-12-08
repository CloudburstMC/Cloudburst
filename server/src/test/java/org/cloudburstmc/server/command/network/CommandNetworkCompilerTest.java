package org.cloudburstmc.server.command.network;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArgumentConstraint;
import org.cloudburstmc.api.command.argument.CommandArgumentType;
import org.cloudburstmc.api.command.argument.CommandArgumentTypes;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.registry.KeyedRegistry;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.protocol.bedrock.data.command.*;
import org.cloudburstmc.server.command.CommandTreeValidator;
import org.cloudburstmc.server.command.defaults.ClearCommand;
import org.cloudburstmc.server.command.defaults.GameruleCommand;
import org.cloudburstmc.server.command.defaults.GiveCommand;
import org.cloudburstmc.server.command.defaults.TimeCommand;
import org.cloudburstmc.server.command.defaults.WeatherCommand;
import org.cloudburstmc.server.registry.CloudCommandRegistry;
import org.cloudburstmc.server.registry.CloudGameRuleRegistry;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class CommandNetworkCompilerTest {

    @Test
    void keepsLiteralPrefixesRequiredAndRepresentsBareExecutionSeparately() {
        LiteralCommandNode<CommandSourceStack> root = Commands.literal("test")
                .executes(context -> 1)
                .then(Commands.literal("first")
                        .executes(context -> 1)
                        .then(Commands.argument("value", CommandArgumentTypes.integer())
                                .executes(context -> 1)))
                .build();

        List<CommandOverloadData> overloads = CommandNetworkCompiler.compileOverloads(root, source(), CommandNetworkData.DEFAULT);

        assertEquals(2, overloads.size());
        assertEquals(2, overloads.getFirst().getOverloads().length);
        assertFalse(overloads.getFirst().getOverloads()[0].isOptional());
        assertTrue(overloads.getFirst().getOverloads()[1].isOptional());
        assertEquals(0, overloads.getLast().getOverloads().length);
    }

    @Test
    void representsAnExecutableRootWithOneOptionalArgumentAsOneOverload() {
        LiteralCommandNode<CommandSourceStack> root = Commands.literal("test")
                .executes(context -> 1)
                .then(Commands.argument("target", new CloudCommandRegistry(BlockTestRegistry.get()).arguments().entity())
                        .executes(context -> 1))
                .build();

        List<CommandOverloadData> overloads = CommandNetworkCompiler.compileOverloads(root, source(), CommandNetworkData.DEFAULT);

        assertEquals(1, overloads.size());
        assertEquals(1, overloads.getFirst().getOverloads().length);
        assertTrue(overloads.getFirst().getOverloads()[0].isOptional());
    }

    @Test
    void preservesRequiredArgumentsAfterExecutableParents() {
        CommandArgumentType<String> rule = CommandArgumentTypes.fixedEnumMapped(
                "rule", "Rule", true,
                Map.of("first", Set.of(CommandArgumentConstraint.CHEATS_ENABLED)),
                value -> value, "first", "second");
        LiteralCommandNode<CommandSourceStack> root = Commands.literal("test")
                .executes(context -> 1)
                .then(Commands.argument("rule", rule)
                        .executes(context -> 1)
                        .then(Commands.argument("value", CommandArgumentTypes.bool())
                                .executes(context -> 1)))
                .build();

        List<CommandOverloadData> overloads = CommandNetworkCompiler.compileOverloads(root, source(), CommandNetworkData.DEFAULT);

        assertEquals(2, overloads.size());
        assertEquals(0, overloads.get(1).getOverloads().length);
        CommandParamData[] parameters = overloads.getFirst().getOverloads();
        assertEquals(2, parameters.length);
        assertFalse(parameters[0].isOptional());
        assertTrue(parameters[0].getOptions().contains(CommandParamOption.HAS_SEMANTIC_CONSTRAINT));
        assertTrue(parameters[1].isOptional());
    }

    @Test
    void groupsGameRulesByValueType() {
        CloudCommandRegistry commandRegistry = new CloudCommandRegistry(BlockTestRegistry.get());
        GameruleCommand command = new GameruleCommand(CloudGameRuleRegistry.get());
        LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal("gamerule");
        command.configure(builder, "gamerule", commandRegistry.arguments());

        List<CommandOverloadData> overloads = CommandNetworkCompiler.compileOverloads(builder.build(), source(), command.networkData());

        assertEquals(4, overloads.size());
        assertEquals(1, overloads.stream().filter(overload -> overload.getOverloads().length == 0).count());

        CommandParamData[] booleanOverload = overload(overloads, "BoolGameRule");
        assertFalse(booleanOverload[0].isOptional());
        assertTrue(booleanOverload[0].getOptions().contains(CommandParamOption.HAS_SEMANTIC_CONSTRAINT));
        assertEquals(Set.of(CommandEnumConstraint.CHEATS_ENABLED), booleanOverload[0].getEnumData().getValues().get("commandblockoutput"));
        assertEquals(Set.of(), booleanOverload[0].getEnumData().getValues().get("dofiretick"));
        assertEquals(List.of("true", "false"), List.copyOf(booleanOverload[1].getEnumData().getValues().keySet()));
        assertTrue(booleanOverload[1].isOptional());

        CommandParamData[] integerOverload = overload(overloads, "IntGameRule");
        assertFalse(integerOverload[0].isOptional());
        assertEquals(Set.of(CommandEnumConstraint.CHEATS_ENABLED), integerOverload[0].getEnumData().getValues().get("functioncommandlimit"));
        assertEquals(Set.of(), integerOverload[0].getEnumData().getValues().get("spawnradius"));
        assertEquals(CommandParam.INT, integerOverload[1].getType());
        assertTrue(integerOverload[1].isOptional());

        CommandParamData[] waypointOverload = overload(overloads, "playerwaypointsRule");
        assertFalse(waypointOverload[0].isOptional());
        assertFalse(waypointOverload[1].isOptional());
        assertEquals("playerwaypointsValues", waypointOverload[1].getEnumData().getName());
    }

    @Test
    void keepsSeparateOverloadsAcrossNonExecutableNodes() {
        LiteralCommandNode<CommandSourceStack> root = Commands.literal("test")
                .executes(context -> 1)
                .then(Commands.literal("branch")
                        .then(Commands.argument("value", CommandArgumentTypes.integer())
                                .executes(context -> 1)))
                .build();

        List<CommandOverloadData> overloads = CommandNetworkCompiler.compileOverloads(root, source(), CommandNetworkData.DEFAULT);

        assertEquals(List.of(2, 0), overloads.stream()
                .map(overload -> overload.getOverloads().length)
                .toList());
        assertFalse(overloads.stream()
                .flatMap(overload -> Arrays.stream(overload.getOverloads()))
                .anyMatch(CommandParamData::isOptional));
    }

    @Test
    void excludesDescendantsHiddenFromSource() {
        LiteralCommandNode<CommandSourceStack> root = Commands.literal("test")
                .then(Commands.literal("visible").executes(context -> 1))
                .then(Commands.literal("hidden")
                        .requires(source -> false)
                        .executes(context -> 1))
                .build();

        List<CommandOverloadData> overloads = CommandNetworkCompiler.compileOverloads(root, source(), CommandNetworkData.DEFAULT);

        assertEquals(1, overloads.size());
        assertEquals("visible", overloads.getFirst().getOverloads()[0].getName());
    }

    @Test
    void expandsRedirectTargetSyntax() {
        LiteralCommandNode<CommandSourceStack> target = Commands.literal("target")
                .then(Commands.argument("value", CommandArgumentTypes.integer()).executes(context -> 1))
                .build();
        LiteralCommandNode<CommandSourceStack> root = Commands.literal("test").redirect(target).build();

        List<CommandOverloadData> overloads = CommandNetworkCompiler.compileOverloads(root, source(), CommandNetworkData.DEFAULT);

        assertEquals(1, overloads.size());
        assertEquals("value", overloads.getFirst().getOverloads()[0].getName());
    }

    @Test
    void preservesMessageArgumentPresentation() {
        LiteralCommandNode<CommandSourceStack> root = Commands.literal("test")
                .then(Commands.argument("message", CommandArgumentTypes.message()).executes(context -> 1))
                .build();

        List<CommandOverloadData> overloads = CommandNetworkCompiler.compileOverloads(root, source(), CommandNetworkData.DEFAULT);

        assertEquals(CommandParam.MESSAGE_ROOT, overloads.getFirst().getOverloads()[0].getType());
    }

    @Test
    void preservesNativeRotationPresentation() {
        LiteralCommandNode<CommandSourceStack> root = Commands.literal("test")
                .then(Commands.argument("rotation", CommandArgumentTypes.rotation()).executes(context -> 1))
                .build();

        CommandParamData parameter = CommandNetworkCompiler.compileOverloads(root, source(), CommandNetworkData.DEFAULT)
                .getFirst()
                .getOverloads()[0];

        assertEquals(CommandParam.R_VALUE, parameter.getType());
    }

    @Test
    void preservesNativeItemRegistryMetadata() {
        CommandArgumentType<ItemType> item = CommandArgumentTypes.item(null, identifier -> Optional.empty(),
                List.of(Identifier.parse("minecraft:stone")));
        LiteralCommandNode<CommandSourceStack> root = Commands.literal("test")
                .then(Commands.argument("item", item).executes(context -> 1))
                .build();

        CommandParamData parameter = CommandNetworkCompiler.compileOverloads(root, source(), CommandNetworkData.DEFAULT)
                .getFirst()
                .getOverloads()[0];

        assertTrue(parameter.getOptions().contains(CommandParamOption.HAS_SEMANTIC_CONSTRAINT));
        assertEquals(List.of(CommandEnumConstraint.ALLOW_ALIASES), List.copyOf(parameter.getEnumData().getValues().get("minecraft:stone")));
        assertTrue(parameter.getEnumData().getValues().containsKey("stone"));
    }

    @Test
    void representsGiveAsOneVanillaOverload() {
        CloudCommandRegistry commandRegistry = new CloudCommandRegistry(BlockTestRegistry.get());
        GiveCommand command = new GiveCommand();
        LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal("give");
        command.configure(builder, "give", commandRegistry.arguments());

        List<CommandOverloadData> overloads = CommandNetworkCompiler.compileOverloads(builder.build(), source(), command.networkData());

        assertEquals(1, overloads.size());
        CommandParamData[] parameters = overloads.getFirst().getOverloads();
        assertEquals(List.of("player", "itemName", "amount", "data", "components"),
                Arrays.stream(parameters).map(CommandParamData::getName).toList());
        assertEquals(CommandParam.JSON, parameters[4].getType());
        assertFalse(parameters[0].isOptional());
        assertFalse(parameters[1].isOptional());
        assertTrue(parameters[2].isOptional());
        assertTrue(parameters[3].isOptional());
        assertTrue(parameters[4].isOptional());
    }

    @Test
    void representsClearAsOneVanillaOverload() {
        CloudCommandRegistry commandRegistry = new CloudCommandRegistry(BlockTestRegistry.get());
        ClearCommand command = new ClearCommand();
        LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal("clear");
        command.configure(builder, "clear", commandRegistry.arguments());

        List<CommandOverloadData> overloads = CommandNetworkCompiler.compileOverloads(builder.build(), source(), command.networkData());

        assertEquals(1, overloads.size());
        assertEquals(CommandPermission.ANY, command.networkData().permission());
        CommandParamData[] parameters = overloads.getFirst().getOverloads();
        assertEquals(List.of("player", "itemName", "data", "maxCount"),
                Arrays.stream(parameters).map(CommandParamData::getName).toList());
        assertEquals("Item", parameters[1].getEnumData().getName());
        assertEquals(CommandParam.INT, parameters[2].getType());
        assertEquals(CommandParam.INT, parameters[3].getType());
        for (CommandParamData parameter : parameters) {
            assertTrue(parameter.isOptional());
        }
    }

    @Test
    void advertisesWeatherSetAndQueryOverloads() {
        WeatherCommand command = new WeatherCommand();
        LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal("weather");
        command.configure(builder, "weather", InterfaceProxy.create(CommandArguments.class));

        List<CommandOverloadData> overloads =
                CommandNetworkCompiler.compileOverloads(builder.build(), source(), command.networkData());

        assertEquals(2, overloads.size());
        assertEquals(CommandPermission.GAME_DIRECTORS, command.networkData().permission());
        assertTrue(command.networkData().flags().isEmpty());
        assertTrue(command.networkData().clientLocalizesDescription());

        CommandParamData[] set = overloads.getFirst().getOverloads();
        assertEquals(2, set.length);
        assertEquals("type", set[0].getName());
        assertParameterEnum(set[0], "WeatherType", false, "clear", "rain", "thunder");
        assertFalse(set[0].isOptional());
        assertEquals(Set.of(CommandParamOption.SUPPRESS_ENUM_AUTOCOMPLETION), set[0].getOptions());
        assertEquals("duration", set[1].getName());
        assertEquals(CommandParam.INT, set[1].getType());
        assertTrue(set[1].isOptional());

        CommandParamData[] query = overloads.getLast().getOverloads();
        assertEquals(1, query.length);
        assertEquals("query", query[0].getName());
        assertParameterEnum(query[0], "WeatherQuery", false, "query");
        assertFalse(query[0].isOptional());
        assertTrue(query[0].getOptions().isEmpty());
    }

    @Test
    void advertisesTimeOverloadsInClientOrder() {
        CloudCommandRegistry registry = new CloudCommandRegistry(BlockTestRegistry.get());
        TimeCommand command = new TimeCommand();
        LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal("time");
        command.configure(builder, "time", registry.arguments());

        LiteralCommandNode<CommandSourceStack> root = builder.build();
        CommandTreeValidator.validate(root);
        List<CommandOverloadData> overloads =
                CommandNetworkCompiler.compileOverloads(root, source(), command.networkData());
        assertEquals(12, overloads.size());
        assertEquals(CommandPermission.ANY, command.networkData().permission());
        assertTrue(command.networkData().flags().isEmpty());

        List<String> modes = List.of("add", "set", "set", "query", "pause", "resume");
        List<String> modeEnums = List.of(
                "TimeModeAdd", "TimeModeSet", "TimeModeSet", "TimeModeQuery", "TimeModePause", "TimeModeResume");
        List<List<String>> names = List.of(
                List.of("mode", "amount"),
                List.of("mode", "amount"),
                List.of("mode", "timeMarkerName", "timeMarkerOccurrence"),
                List.of("mode", "time"),
                List.of("mode"),
                List.of("mode"));

        for (int index = 0; index < overloads.size(); index++) {
            int modeIndex = index % modes.size();
            boolean namedClock = index >= modes.size();
            CommandParamData[] parameters = overloads.get(index).getOverloads();
            List<String> expectedNames = new ArrayList<>();
            int prefix = namedClock ? 2 : 0;
            if (namedClock) {
                expectedNames.addAll(List.of("command", "clockName"));
                assertParameterEnum(parameters[0], "TimeOfCommand", false, "of");
                assertParameterEnum(parameters[1], "WorldClocks", true, "minecraft:overworld");
            }
            expectedNames.addAll(namedClock && modeIndex == 3 ? List.of("mode", "clockQuery") : names.get(modeIndex));
            assertEquals(expectedNames, Arrays.stream(parameters).map(CommandParamData::getName).toList());
            assertParameterEnum(parameters[prefix], modeEnums.get(modeIndex), false, modes.get(modeIndex));
            assertEquals(modeIndex == 2 ? List.of("timeMarkerOccurrence") : List.of(),
                    Arrays.stream(parameters).filter(CommandParamData::isOptional).map(CommandParamData::getName).toList());

            switch (modeIndex) {
                case 0, 1 -> assertEquals(CommandParam.INT, parameters[prefix + 1].getType());
                case 2 -> {
                    assertEquals(CommandParam.CLOCK_TIME_MARKER_NAME, parameters[prefix + 1].getType());
                    assertParameterEnum(parameters[prefix + 2], "TimeMarkerOccurrence", false, "next", "previous", "stay");
                }
                case 3 -> {
                    if (namedClock) {
                        assertParameterEnum(parameters[prefix + 1], "ClockTimeQuery", false, "time");
                    } else {
                        assertParameterEnum(parameters[prefix + 1], "TimeQuery2", false, "time", "daytime", "gametime", "day");
                    }
                }
            }
        }
    }

    @Test
    void parsesClockAndMarkerArgumentsThroughBrigadier() {
        CloudCommandRegistry registry = new CloudCommandRegistry(BlockTestRegistry.get());
        LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal("time");
        new TimeCommand().configure(builder, "time", registry.arguments());
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        dispatcher.register(builder);

        ParseResults<CommandSourceStack> parsed = dispatcher.parse("time of minecraft:overworld set minecraft:noon previous", source());
        assertFalse(parsed.getReader().canRead());
        CommandContext<CommandSourceStack> context = parsed.getContext().build(parsed.getReader().getString());
        assertNotNull(context.getCommand());
        assertEquals("minecraft:overworld", context.getArgument("clockName", String.class));
        assertEquals("minecraft:noon", context.getArgument("timeMarkerName", String.class));
        assertEquals("previous", context.getArgument("timeMarkerOccurrence", String.class));
    }

    @Test
    void resolvesRegistryItemsIndependentlyFromLiveSuggestions() throws CommandSyntaxException {
        MutableItemRegistry registry = new MutableItemRegistry();
        ItemType hidden = registry.register("minecraft:hidden");
        CommandArgumentType<ItemType> item = CommandArgumentTypes.item(null, registry,
                candidate -> candidate != hidden);

        assertSame(hidden, item.parse(new StringReader("minecraft:hidden")));
        assertFalse(item.getValues().contains("minecraft:hidden"));

        ItemType custom = registry.register("example:custom_block");
        assertTrue(item.getValues().contains(custom.getId().toString()));
    }

    @Test
    void rejectsConflictingGlobalEnumDefinitions() {
        CommandEnumData first = new CommandEnumData("Mode", Map.of("first", Set.of()), false);
        CommandEnumData second = new CommandEnumData("Mode", Map.of("second", Set.of()), false);

        assertThrows(IllegalStateException.class, () -> CommandNetworkCompiler.validateEnumDefinitions(List.of(command("first", first), command("second", second))));
    }

    @Test
    void acceptsSharedGlobalEnumDefinitions() {
        CommandEnumData definition = new CommandEnumData("Boolean", Map.of("false", Set.of(), "true", Set.of()), false);
        CommandNetworkCompiler.validateEnumDefinitions(List.of(command("first", definition), command("second", definition)));
    }

    private static CommandData command(String name, CommandEnumData definition) {
        CommandParamData parameter = new CommandParamData();
        parameter.setName("value");
        parameter.setEnumData(definition);
        return new CommandData(name, "", Set.of(), CommandPermission.ANY, null, Collections.emptyList(),
                new CommandOverloadData[]{new CommandOverloadData(false, new CommandParamData[]{parameter})});
    }

    private static void assertParameterEnum(CommandParamData parameter, String name, boolean soft, String... values) {
        CommandEnumData data = parameter.getEnumData();
        assertNotNull(data);
        assertEquals(name, data.getName());
        assertEquals(soft, data.isSoft());
        assertEquals(List.of(values), List.copyOf(data.getValues().keySet()));
    }

    private static CommandParamData[] overload(List<CommandOverloadData> overloads, String enumName) {
        return overloads.stream()
                .map(CommandOverloadData::getOverloads)
                .filter(parameters -> parameters.length > 0)
                .filter(parameters -> parameters[0].getEnumData() != null)
                .filter(parameters -> enumName.equals(parameters[0].getEnumData().getName()))
                .findFirst()
                .orElseThrow();
    }

    private static CommandSourceStack source() {
        return new CommandSourceStack() {
            @Override
            public CommandSender sender() {
                return InterfaceProxy.create(CommandSender.class, Map.of("hasPermission", true));
            }

            @Override
            public @Nullable Entity executor() {
                return null;
            }

            @Override
            public Location location() {
                throw new UnsupportedOperationException();
            }

            @Override
            public void sendSuccess(Component message, boolean broadcast) {
            }

            @Override
            public void sendFailure(Component message) {
            }

            @Override
            public CommandSourceStack withLocation(Location location) {
                throw new UnsupportedOperationException();
            }

            @Override
            public CommandSourceStack withExecutor(Entity executor) {
                throw new UnsupportedOperationException();
            }
        };
    }

    private static class MutableItemRegistry implements KeyedRegistry<ItemType> {
        private final Map<Identifier, ItemType> items = new LinkedHashMap<>();

        public ItemType register(String identifier) {
            ItemType item = ItemType.of(Identifier.parse(identifier));
            this.items.put(item.getId(), item);
            return item;
        }

        @Override
        public Optional<ItemType> get(Identifier id) {
            return Optional.ofNullable(this.items.get(id));
        }

        @Override
        public Identifier getId(ItemType value) {
            if (!this.items.containsValue(value)) {
                throw new IllegalArgumentException(value.getId() + " is not registered");
            }

            return value.getId();
        }

        @Override
        public Collection<ItemType> values() {
            return List.copyOf(this.items.values());
        }

        @Override
        public void close() {
        }
    }
}
