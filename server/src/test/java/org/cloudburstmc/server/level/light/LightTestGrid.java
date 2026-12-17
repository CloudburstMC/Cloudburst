package org.cloudburstmc.server.level.light;

import com.google.common.base.Preconditions;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.registry.CloudBlockRegistry;
import org.cloudburstmc.server.testutil.BlockTestRegistry;

import java.util.*;
import java.util.stream.Stream;

/**
 * Mutable {@link LightAccess} over a bounded box for engine tests.
 *
 * <p>Writes outside the loaded box or height fail. Reads outside return air
 * or 0 like production.
 */
public class LightTestGrid implements LightAccess {

    private static final CloudBlockRegistry REGISTRY = BlockTestRegistry.get();
    private static final LightStateCache STATES = new LightStateCache(REGISTRY);

    public final Map<Vector3i, BlockState> blocks = new HashMap<>();
    public final Map<Vector3i, BlockState> secondary = new HashMap<>();
    public final Map<Vector3i, Integer> lights = new HashMap<>();

    public int minX;
    public int maxX;
    public int minZ;
    public int maxZ;

    private final int minY;
    private final int maxY;

    public LightTestGrid(int minX, int maxX, int minZ, int maxZ, int minY, int maxY) {
        this.minX = minX;
        this.maxX = maxX;
        this.minZ = minZ;
        this.maxZ = maxZ;
        this.minY = minY;
        this.maxY = maxY;
    }

    @Override
    public int minHeight() {
        return this.minY;
    }

    @Override
    public int maxHeight() {
        return this.maxY;
    }

    @Override
    public boolean isLoaded(int x, int z) {
        return x >= this.minX && x <= this.maxX && z >= this.minZ && z <= this.maxZ;
    }

    @Override
    public BlockState primary(int x, int y, int z) {
        if (!this.isLoaded(x, z) || y < this.minY || y >= this.maxY) {
            return BlockStates.AIR;
        }

        return this.blocks.getOrDefault(Vector3i.from(x, y, z), BlockStates.AIR);
    }

    @Override
    public BlockState secondary(int x, int y, int z) {
        if (!this.isLoaded(x, z) || y < this.minY || y >= this.maxY) {
            return BlockStates.AIR;
        }

        return this.secondary.getOrDefault(Vector3i.from(x, y, z), BlockStates.AIR);
    }

    @Override
    public int light(int x, int y, int z) {
        if (!this.isLoaded(x, z) || y < this.minY || y >= this.maxY) {
            return 0;
        }

        return this.lights.getOrDefault(Vector3i.from(x, y, z), 0);
    }

    @Override
    public void setLight(int x, int y, int z, int light) {
        Preconditions.checkArgument(this.isLoaded(x, z) && y >= this.minY && y < this.maxY,
                "position outside the loaded box: %s, %s, %s", x, y, z);
        this.lights.put(Vector3i.from(x, y, z), light);
    }

    @Override
    public boolean isEmptySection(int x, int y, int z) {
        if (y < this.minY || y >= this.maxY) {
            return true;
        }

        int sectionX = x >> 4;
        int sectionZ = z >> 4;
        int sectionY = (y - this.minY) >> 4;
        return Stream.concat(this.blocks.entrySet().stream(), this.secondary.entrySet().stream()).noneMatch(entry -> {
            Vector3i position = entry.getKey();
            return entry.getValue() != BlockStates.AIR && position.getX() >> 4 == sectionX
                    && position.getZ() >> 4 == sectionZ && (position.getY() - this.minY) >> 4 == sectionY;
        });
    }

    @Override
    public void fillSection(int x, int y, int z, int light) {
        int fromX = x & ~15;
        int fromZ = z & ~15;
        int fromY = this.minY + ((y - this.minY) & ~15);
        for (int bx = fromX; bx < fromX + 16; bx++) {
            for (int bz = fromZ; bz < fromZ + 16; bz++) {
                if (!this.isLoaded(bx, bz)) {
                    continue;
                }
                for (int by = fromY; by < Math.min(fromY + 16, this.maxY); by++) {
                    this.setLight(bx, by, bz, light);
                }
            }
        }
    }

    @Override
    public boolean mayEmitLight(int x, int y, int z) {
        return !this.isEmptySection(x, y, z) && sectionPositions(x, y, z).stream()
                .anyMatch(position -> STATES.emission(this.primary(position.getX(), position.getY(), position.getZ()),
                        this.secondary(position.getX(), position.getY(), position.getZ())) > 0);
    }

    @Override
    public boolean isUniformLight(int x, int y, int z, int light) {
        return sectionPositions(x, y, z).stream()
                .allMatch(position -> this.light(position.getX(), position.getY(), position.getZ()) == light);
    }

    private List<Vector3i> sectionPositions(int x, int y, int z) {
        List<Vector3i> positions = new ArrayList<>();
        if (y < this.minY || y >= this.maxY) {
            return positions;
        }
        int fromX = x & ~15;
        int fromZ = z & ~15;
        int fromY = this.minY + ((y - this.minY) & ~15);
        for (int bx = fromX; bx < fromX + 16; bx++) {
            for (int bz = fromZ; bz < fromZ + 16; bz++) {
                for (int by = fromY; by < Math.min(fromY + 16, this.maxY); by++) {
                    positions.add(Vector3i.from(bx, by, bz));
                }
            }
        }
        return positions;
    }

    @Override
    public LightStateCache states() {
        return STATES;
    }

    int lightAt(Vector3i position) {
        return this.light(position.getX(), position.getY(), position.getZ());
    }

    /**
     * Runs propagation to completion.
     *
     * @param access      the light access
     * @param propagation the propagation queues
     */
    static void drain(LightAccess access, LightPropagation propagation) {
        propagation.drain(access);
    }

    void initializeBlock(int chunkX) {
        LightPropagation propagation = new LightPropagation(LightChannel.BLOCK);
        BlockLightEngine.initialize(this, chunkX, 0, propagation);
        drain(this, propagation);
    }

    void updateBlock(Collection<Vector3i> changed) {
        LightPropagation propagation = new LightPropagation(LightChannel.BLOCK);

        for (Vector3i position : changed) {
            propagation.invalidate(this, LightPositions.pack(position.getX(), position.getY(), position.getZ()));
        }

        drain(this, propagation);
    }

    void initializeSky() {
        LightPropagation propagation = new LightPropagation(LightChannel.SKY);
        SkyLightEngine.initialize(this, 0, 0);
        SkyLightEngine.spread(this, 0, 0, propagation);
        drain(this, propagation);
    }

    void updateSky(Collection<Vector3i> changed) {
        LightPropagation propagation = new LightPropagation(LightChannel.SKY);

        for (Vector3i position : changed) {
            propagation.invalidate(this, LightPositions.pack(position.getX(), position.getY(), position.getZ()));
        }

        drain(this, propagation);
    }
}
