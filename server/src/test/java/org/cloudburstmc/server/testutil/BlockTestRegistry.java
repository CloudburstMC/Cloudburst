package org.cloudburstmc.server.testutil;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

/**
 * Shared registry for tests using the globally bound built-in block types and palette.
 */
@UtilityClass
public class BlockTestRegistry {

    private static final CloudBlockRegistry REGISTRY = createRegistry();

    public static void ensureInitialized() {
        // Class initialization creates and binds the shared registry.
    }

    public static CloudBlockRegistry get() {
        return REGISTRY;
    }

    private static CloudBlockRegistry createRegistry() {
        CloudBlockRegistry registry = CloudBlockRegistry.initialize();
        registry.close();
        return registry;
    }
}
