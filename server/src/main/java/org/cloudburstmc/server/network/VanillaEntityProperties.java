package org.cloudburstmc.server.network;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.nbt.NBTInputStream;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.nbt.NbtUtils;
import org.cloudburstmc.protocol.bedrock.data.entity.IntEntityProperty;
import org.cloudburstmc.protocol.bedrock.packet.SyncEntityPropertyPacket;
import org.cloudburstmc.server.registry.RegistryUtils;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

@UtilityClass
public class VanillaEntityProperties {

    private static final NbtMap DEFINITIONS = load();

    public static List<SyncEntityPropertyPacket> createPackets() {
        return DEFINITIONS.keySet().stream().sorted().map(key -> {
            SyncEntityPropertyPacket packet = new SyncEntityPropertyPacket();
            packet.setData(DEFINITIONS.getCompound(key));
            return packet;
        }).toList();
    }

    public static IntEntityProperty booleanValue(EntityType<?> type, String property, boolean value) {
        int index = 0;
        for (NbtMap definition : DEFINITIONS.getCompound(type.getId().toString()).getList("properties", NbtType.COMPOUND)) {
            if (definition.getString("name").equals(property)) {
                if (definition.getInt("type") != 2) {
                    throw new IllegalArgumentException("Entity property is not boolean: " + property);
                }

                return new IntEntityProperty(index, value ? 1 : 0);
            }

            if (definition.getInt("type") != 1) {
                index++;
            }
        }

        throw new IllegalArgumentException("Unknown entity property " + property + " for " + type.getId());
    }

    public static IntEntityProperty enumValue(EntityType<?> type, String property, String value) {
        int index = 0;
        for (NbtMap definition : DEFINITIONS.getCompound(type.getId().toString()).getList("properties", NbtType.COMPOUND)) {
            if (definition.getString("name").equals(property)) {
                int ordinal = definition.getList("enum", NbtType.STRING).indexOf(value);
                if (definition.getInt("type") != 3 || ordinal < 0) {
                    throw new IllegalArgumentException("Invalid entity property value: " + property + "=" + value);
                }

                return new IntEntityProperty(index, ordinal);
            }

            if (definition.getInt("type") != 1) {
                index++;
            }
        }

        throw new IllegalArgumentException("Unknown entity property " + property + " for " + type.getId());
    }

    private static NbtMap load() {
        try (InputStream input = RegistryUtils.getOrAssertResource("data/entity_properties.nbt");
             NBTInputStream reader = NbtUtils.createGZIPReader(input)) {
            return (NbtMap) reader.readTag();
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
}
