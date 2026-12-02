package org.cloudburstmc.server.event.server;

import org.cloudburstmc.api.event.player.CancellablePlayerEvent;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;

public class PlayerPacketSendEvent extends CancellablePlayerEvent {

    private final BedrockPacket packet;

    public PlayerPacketSendEvent(Player player, BedrockPacket packet) {
        super(player);
        this.packet = packet;
    }

    public BedrockPacket getPacket() {
        return packet;
    }
}
