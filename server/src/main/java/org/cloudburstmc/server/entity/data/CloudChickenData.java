package org.cloudburstmc.server.entity.data;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.cloudburstmc.api.entity.passive.ChickenVariant;

@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
public class CloudChickenData extends CloudAgeableMobData {

    public static final String VARIANT_KEY = "variant";

    @JsonProperty(VARIANT_KEY)
    private ChickenVariant variant;

    @JsonProperty("EggLayTime")
    private Integer eggLayTime;
}
