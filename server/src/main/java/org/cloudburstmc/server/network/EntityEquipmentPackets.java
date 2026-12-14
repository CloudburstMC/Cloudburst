package org.cloudburstmc.server.network;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.cloudburstmc.protocol.bedrock.packet.MobArmorEquipmentPacket;
import org.cloudburstmc.protocol.bedrock.packet.MobEquipmentPacket;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.CloudEquippedLivingEntity;
import org.cloudburstmc.server.item.ItemStackPacketCodec;

@UtilityClass
public class EntityEquipmentPackets {

    public static MobArmorEquipmentPacket armor(CloudEquippedLivingEntity entity) {
        MobArmorEquipmentPacket packet = new MobArmorEquipmentPacket();
        packet.setRuntimeEntityId(entity.getRuntimeId());
        packet.setHelmet(ItemStackPacketCodec.toNetwork(entity.getArmor().getHelmet()));
        packet.setChestplate(ItemStackPacketCodec.toNetwork(entity.getArmor().getChestplate()));
        packet.setLeggings(ItemStackPacketCodec.toNetwork(entity.getArmor().getLeggings()));
        packet.setBoots(ItemStackPacketCodec.toNetwork(entity.getArmor().getBoots()));
        packet.setBody(ItemData.AIR);
        return packet;
    }

    public static MobEquipmentPacket hand(CloudEntity entity, ItemStack item, int containerId, int slot, int hotbarSlot) {
        MobEquipmentPacket packet = new MobEquipmentPacket();
        packet.setRuntimeEntityId(entity.getRuntimeId());
        packet.setItem(ItemStackPacketCodec.toNetwork(item));
        packet.setContainerId(containerId);
        packet.setInventorySlot(slot);
        packet.setHotbarSlot(hotbarSlot);
        return packet;
    }
}
