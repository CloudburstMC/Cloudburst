package org.cloudburstmc.server.entity.data;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.server.nbt.annotation.NbtCodec;
import org.cloudburstmc.server.nbt.codec.DyeDataIntCodec;

@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class CloudCushionData extends CloudEntityData {

    @JsonProperty("Color")
    @NbtCodec(DyeDataIntCodec.class)
    private DyeColor color = DyeColor.WHITE;
}
