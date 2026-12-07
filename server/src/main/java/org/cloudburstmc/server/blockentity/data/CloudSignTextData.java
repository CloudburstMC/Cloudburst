package org.cloudburstmc.server.blockentity.data;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.cloudburstmc.api.blockentity.SignText;

import static com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility.ANY;
import static com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility.NONE;

@JsonAutoDetect(fieldVisibility = ANY, getterVisibility = NONE, isGetterVisibility = NONE, setterVisibility = NONE)
@Getter
@Setter
@EqualsAndHashCode
@NoArgsConstructor
public class CloudSignTextData {

    @JsonProperty("Text")
    private String text = "";

    @JsonProperty("FilteredText")
    private String filteredText = "";

    @JsonProperty("TextOwner")
    private String textOwner = "";

    @JsonProperty("SignTextColor")
    private int signTextColor = SignText.EMPTY.color();

    @JsonProperty("IgnoreLighting")
    private boolean ignoreLighting;

    @JsonProperty("HideGlowOutline")
    private boolean hideGlowOutline;

    @JsonProperty("PersistFormatting")
    private boolean persistFormatting = true;

    public SignText toSignText() {
        return new SignText(this.text, this.textOwner, this.signTextColor, this.ignoreLighting, this.hideGlowOutline, this.persistFormatting);
    }

    public void apply(SignText value) {
        this.text = value.text();
        this.filteredText = "";
        this.textOwner = value.owner();
        this.signTextColor = value.color();
        this.ignoreLighting = value.ignoreLighting();
        this.hideGlowOutline = value.hideGlowOutline();
        this.persistFormatting = value.persistFormatting();
    }
}
