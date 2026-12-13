package org.cloudburstmc.server.network;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.protocol.bedrock.data.skin.SerializedSkin;
import org.cloudburstmc.protocol.bedrock.packet.PlayerListPacket;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Builds the packets that add players to the player list and remove them from it.
 */
@UtilityClass
public class PlayerListPackets {

    public static PlayerListPacket additions(List<Profile> profiles) {
        PlayerListPacket packet = new PlayerListPacket();
        for (Profile profile : profiles) {
            PlayerListPacket.Entry entry = new PlayerListPacket.Entry(profile.serverId());
            entry.setAction(PlayerListPacket.Action.ADD);
            entry.setName(profile.name());
            entry.setEntityId(profile.entityId());
            entry.setSkin(profile.skin());
            entry.setTrustedSkin(profile.skin().isTrusted());
            entry.setColor(profile.skin().getColor());
            entry.setXuid(profile.xuid());
            entry.setPlatformChatId("");
            packet.getEntries().add(entry);
        }

        return packet;
    }

    public static PlayerListPacket removal(UUID serverId) {
        PlayerListPacket packet = new PlayerListPacket();
        PlayerListPacket.Entry entry = new PlayerListPacket.Entry(serverId);
        entry.setAction(PlayerListPacket.Action.REMOVE);
        packet.getEntries().add(entry);
        return packet;
    }

    public static <T> PlayerListPacket snapshot(Iterable<T> players, Predicate<? super T> visible, Function<? super T, Profile> describe) {
        List<Profile> profiles = new ArrayList<>();
        for (T player : players) {
            if (visible.test(player)) {
                profiles.add(describe.apply(player));
            }
        }

        return additions(profiles);
    }

    public static <T> List<T> viewers(Iterable<T> candidates, Predicate<? super T> visible) {
        List<T> selected = new ArrayList<>();
        candidates.forEach(candidate -> {
            if (visible.test(candidate)) {
                selected.add(candidate);
            }
        });
        return selected;
    }

    public static <T> List<T> incrementalViewers(Iterable<T> candidates, UUID subject, Function<? super T, UUID> identity, Predicate<? super T> visible) {
        return viewers(candidates, candidate -> !subject.equals(identity.apply(candidate)) && visible.test(candidate));
    }

    public record Profile(UUID serverId, long entityId, String name, SerializedSkin skin, String xuid) { }
}
