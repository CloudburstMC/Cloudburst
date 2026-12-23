package org.cloudburstmc.server.level;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.protocol.bedrock.packet.PlayerFogPacket;

import java.util.List;

import static com.google.common.base.Preconditions.checkArgument;

@UtilityClass
public class FogStacks {

    /**
     * The most fog settings a client accepts.
     */
    private static final int MAX_SIZE = 16;

    /**
     * Returns an unmodifiable copy of a fog stack, checking that a client accepts it.
     *
     * @throws IllegalArgumentException if there are more than 16 fog settings
     */
    public static List<Identifier> copyOf(List<Identifier> fogStack) {
        checkArgument(fogStack.size() <= MAX_SIZE, "A fog stack can have at most %s fog settings", MAX_SIZE);
        return List.copyOf(fogStack);
    }

    public static PlayerFogPacket packet(List<Identifier> fogStack) {
        PlayerFogPacket packet = new PlayerFogPacket();
        for (Identifier fog : fogStack) {
            packet.getFogStack().add(fog.toString());
        }
        return packet;
    }
}
