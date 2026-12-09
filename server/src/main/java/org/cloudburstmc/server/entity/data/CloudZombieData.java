package org.cloudburstmc.server.entity.data;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
public class CloudZombieData extends CloudMobData {

    @JsonProperty("FreezingTime")
    private int freezingTime;

    @JsonProperty("FrostbiteConversionTime")
    private int frostbiteConversionTime = -1;
}
