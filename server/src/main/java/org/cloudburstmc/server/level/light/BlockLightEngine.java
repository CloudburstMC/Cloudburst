package org.cloudburstmc.server.level.light;

import lombok.experimental.UtilityClass;

/**
 * Writes a chunk's block light from scratch and seeds propagation.
 */
@UtilityClass
public class BlockLightEngine {

    /**
     * Writes a chunk's emission and queues its light sources, then queues the lit cells of neighboring chunks next
     * to its border so their light flows in when the queue is propagated.
     *
     * <p>Sections without a light-emitting block are darkened in one go and not walked. Light is pulled in only from
     * neighboring sections that have some.
     */
    public static void initialize(LightAccess access, int chunkX, int chunkZ, LightPropagation into) {
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;

        for (int sectionY = access.minHeight(); sectionY < access.maxHeight(); sectionY += 16) {
            if (!access.mayEmitLight(minX, sectionY, minZ)) {
                if (!access.isUniformLight(minX, sectionY, minZ, 0)) {
                    access.fillSection(minX, sectionY, minZ, 0);
                }
                continue;
            }

            int sectionTop = Math.min(sectionY + 16, access.maxHeight());
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = sectionY; y < sectionTop; y++) {
                        int emission = access.states().emission(
                                access.primary(minX + x, y, minZ + z),
                                access.secondary(minX + x, y, minZ + z)
                        );

                        if (access.light(minX + x, y, minZ + z) != emission) {
                            access.setLight(minX + x, y, minZ + z, emission);
                        }

                        if (emission > 0) {
                            into.source(LightPositions.pack(minX + x, y, minZ + z));
                        }
                    }
                }
            }
        }

        LightPositions.forNeighbourBorder(chunkX, chunkZ, access.minHeight(), access.maxHeight(), access.minHeight(),
                (x, y, z) -> !access.isUniformLight(x, y, z, 0), (x, y, z, intoChunk) -> sourceIfLit(access, into, x, y, z));
    }

    private static void sourceIfLit(LightAccess access, LightPropagation into, int x, int y, int z) {
        if (access.isLoaded(x, z) && access.light(x, y, z) > 0) {
            into.source(LightPositions.pack(x, y, z));
        }
    }
}
