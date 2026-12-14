package org.cloudburstmc.server.entity.data;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.cloudburstmc.api.entity.passive.WolfSoundVariant;

@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
public class CloudWolfData extends CloudMobData {

    public static final String SOUND_VARIANT_KEY = "sound_variant";

    @JsonProperty(SOUND_VARIANT_KEY)
    private WolfSoundVariant soundVariant;
}
