package org.cloudburstmc.server.nbt.codec;

import lombok.NoArgsConstructor;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.nbt.NbtKindMismatchException;
import org.cloudburstmc.server.nbt.NbtValueCodec;

@NoArgsConstructor
public class BlockPositionCodec implements NbtValueCodec<Vector3i> {

    @Override
    public Object toNbt(Vector3i value) {
        return new int[]{value.getX(), value.getY(), value.getZ()};
    }

    @Override
    public Vector3i fromNbt(Object nbt) {
        if (!(nbt instanceof int[] position) || position.length != 3) {
            throw new NbtKindMismatchException("Expected three integer block coordinates");
        }

        return Vector3i.from(position[0], position[1], position[2]);
    }
}
