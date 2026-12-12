package org.cloudburstmc.server.registry;

import org.cloudburstmc.api.level.chunk.ChunkGeneratorFactory;
import org.cloudburstmc.api.registry.Registry;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.server.level.generator.GeneratorFactory;
import org.cloudburstmc.server.level.generator.GeneratorSettingsCodec;
import org.cloudburstmc.server.level.generator.PluginChunkGenerator;
import org.cloudburstmc.server.level.generator.impl.FlatGenerator;
import org.cloudburstmc.server.level.generator.impl.VoidGenerator;
import org.cloudburstmc.server.level.generator.standard.StandardGenerator;
import tools.jackson.core.JacksonException;

import java.util.*;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkState;

public class GeneratorRegistry implements Registry {
    private static final GeneratorRegistry INSTANCE = new GeneratorRegistry();

    private final Map<Identifier, GeneratorFactory> generators = new IdentityHashMap<>();
    private final List<WeightedIdentifier> fallback = new ArrayList<>();
    private volatile boolean closed;

    private GeneratorRegistry() {
        this.registerBuiltInGenerators();
    }

    public static GeneratorRegistry get() {
        return INSTANCE;
    }

    public synchronized <T> void registerCustom(Identifier identifier, Class<T> settingsType, ChunkGeneratorFactory<T> factory) {
        Objects.requireNonNull(settingsType, "settingsType");
        Objects.requireNonNull(factory, "factory");
        this.register(identifier, (seed, options) -> {
            T settings;
            try {
                settings = GeneratorSettingsCodec.decode(options, settingsType);
            } catch (JacksonException | IllegalArgumentException failure) {
                throw new IllegalArgumentException("Invalid settings for generator " + identifier, failure);
            }
            return new PluginChunkGenerator(Objects.requireNonNull(factory.create(seed, settings), "generator"), settings);
        });
    }

    public GeneratorFactory getGeneratorFactory(Identifier identifier) {
        Objects.requireNonNull(identifier, "identifier");

        GeneratorFactory factory = this.generators.get(identifier);
        checkArgument(factory != null, "Unknown generator: %s", identifier);
        return factory;
    }

    public Identifier getFallback() {
        return this.fallback.getFirst().identifier();
    }

    public boolean isRegistered(Identifier identifier) {
        return this.generators.containsKey(identifier);
    }

    @Override
    public synchronized void close() {
        if (this.closed) {
            return;
        }

        this.closed = true;

        this.fallback.sort(Comparator.comparingInt(WeightedIdentifier::weight));
    }

    private void registerBuiltInGenerators() {
        this.registerBuiltIn(StandardGenerator.ID, StandardGenerator.FACTORY, 1000);
        this.registerBuiltIn(FlatGenerator.ID, FlatGenerator::new, 500);
        this.registerBuiltIn(VoidGenerator.ID, VoidGenerator::new, 1);
    }

    private void registerBuiltIn(Identifier identifier, GeneratorFactory factory, int fallbackWeight) {
        this.register(identifier, factory);
        this.fallback.add(new WeightedIdentifier(identifier, fallbackWeight));
    }

    private void register(Identifier identifier, GeneratorFactory factory) {
        checkClosed();
        Objects.requireNonNull(identifier, "identifier");
        Objects.requireNonNull(factory, "factory");

        checkArgument(!this.generators.containsKey(identifier), "Generator is already registered: %s", identifier);
        this.generators.put(identifier, factory);
    }

    private void checkClosed() {
        checkState(!this.closed, "Generator registration has closed");
    }

    private record WeightedIdentifier(Identifier identifier, int weight) {
    }
}
