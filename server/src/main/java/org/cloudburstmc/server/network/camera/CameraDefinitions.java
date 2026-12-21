package org.cloudburstmc.server.network.camera;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.protocol.bedrock.data.camera.CameraPreset;
import org.cloudburstmc.protocol.bedrock.packet.CameraPresetsPacket;
import org.cloudburstmc.protocol.common.DefinitionRegistry;
import org.cloudburstmc.protocol.common.NamedDefinition;
import org.cloudburstmc.protocol.common.SimpleDefinitionRegistry;

import java.util.List;

@UtilityClass
public class CameraDefinitions {

    private static final List<String> IDENTIFIERS = List.of("minecraft:first_person", "minecraft:free", "minecraft:third_person", "minecraft:third_person_front");

    public static final DefinitionRegistry<NamedDefinition> DEFINITIONS;
    public static final NamedDefinition FREE;

    static {
        SimpleDefinitionRegistry.Builder<NamedDefinition> builder = SimpleDefinitionRegistry.<NamedDefinition>builder();
        for (int i = 0; i < IDENTIFIERS.size(); i++) {
            builder.add(new CameraDefinition(IDENTIFIERS.get(i), i));
        }
        DEFINITIONS = builder.build();
        FREE = DEFINITIONS.getDefinition("minecraft:free");
    }

    public static CameraPresetsPacket packet() {
        CameraPresetsPacket packet = new CameraPresetsPacket();
        IDENTIFIERS.forEach(id -> packet.getPresets().add(CameraPreset.builder().identifier(id).build()));
        return packet;
    }

    private record CameraDefinition(String identifier, int runtimeId) implements NamedDefinition {

        @Override
        public String getIdentifier() {
            return this.identifier;
        }

        @Override
        public int getRuntimeId() {
            return this.runtimeId;
        }
    }
}
