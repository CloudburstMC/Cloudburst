package org.cloudburstmc.server.network.dialog;

import org.cloudburstmc.api.dialog.*;
import org.cloudburstmc.server.ServerJson;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DialogCodecTest {

    @Test
    void matchesCapturedVanillaCustomDialogVariables() throws IOException {
        DialogProperty<String> name = DialogProperty.text("Alex");
        CustomDialog dialog = CustomDialog.builder("DDUI capture - custom")
                .header("Controls").label("Server update: 0").label(DialogValue.translated("gui.done"))
                .divider().spacer()
                .element(new DialogElement.TextField(DialogValue.constant("Name"), name,
                        DialogOptions.builder().description(DialogValue.constant("Editable text")).build()))
                .element(new DialogElement.Toggle(DialogValue.constant("Enabled"), DialogProperty.bool(true),
                        DialogOptions.builder().description(DialogValue.constant("Editable boolean")).build()))
                .element(new DialogElement.Dropdown(DialogValue.constant("Colour"), DialogProperty.number(20), List.of(
                        new DropdownItem("Red", 10, "First item"), new DropdownItem("Green", 20, "Second item"),
                        new DropdownItem("Blue", 30, "Third item")),
                        DialogOptions.builder().description(DialogValue.constant("Values are 10, 20 and 30")).build()))
                .element(new DialogElement.Slider(DialogValue.constant("Amount"), DialogProperty.number(5), 0, 10, 0.5,
                        DialogOptions.builder().description(DialogValue.constant("Half-step slider")).build()))
                .label("This label can be hidden")
                .element(new DialogElement.Button("counter", DialogValue.constant("Click counter"),
                        DialogOptions.builder().tooltip(DialogValue.constant("Click twice to capture repeated actions")).build()))
                .button("disabled", "Toggle text field disabled").button("visible", "Toggle label visibility")
                .button("reset", "Reset inputs").build();

        DialogCodec.Layout layout = DialogCodec.encode(dialog, (int) 2212319656L);
        assertEquals("minecraft:custom_form", layout.screenId());
        Map<String, Object> actual = new HashMap<>();
        for (DialogCodec.Variable variable : layout.variables()) {
            actual.put(variable.name(), variable.source().initialValue());
        }

        try (InputStream input = getClass().getResourceAsStream("/ui/vanilla-custom-2259.json")) {
            assertNotNull(input);
            Map<String, Object> captured = ServerJson.MAPPER.readValue(input,
                    new tools.jackson.core.type.TypeReference<Map<String, Object>>() {});
            for (Map.Entry<String, Object> entry : captured.entrySet()) {
                String key = entry.getKey();
                assertTrue(actual.containsKey(key), key);
                if (key.endsWith(".items") || key.endsWith("layout[2].text")) {
                    assertEquals(ServerJson.MAPPER.readTree((String) entry.getValue()),
                            ServerJson.MAPPER.readTree((String) actual.get(key)), key);
                } else if (entry.getValue() instanceof Number number) {
                    assertEquals(number.doubleValue(), ((Number) actual.get(key)).doubleValue(), key);
                } else if (!key.endsWith("closeButton.label")) {
                    assertEquals(entry.getValue(), actual.get(key), key);
                }
            }
        }

        String close = "minecraft.custom_form_data_2212319656.closeButton.label";
        assertEquals(true, actual.get(close + ".__is_object"));
        assertEquals("gui.close", ServerJson.MAPPER.readTree((String) actual.get(close))
                .get("rawtext").get(0).get("translate").stringValue());

        assertTrue(layout.variables().stream().filter(variable -> variable.name().endsWith("layout[5].text"))
                .findFirst().orElseThrow().writable());
        assertFalse(layout.variables().stream().filter(variable -> variable.name().endsWith(".title"))
                .findFirst().orElseThrow().writable());
    }

    @Test
    void usesMessageBoxSelectionActionsAndHidesTheThirdButton() {
        DialogCodec.Layout layout = DialogCodec.encode(new MessageDialog("Title", "Body", "Yes", "No"), 7);
        assertEquals("minecraft:message_box", layout.screenId());
        DialogCodec.Variable first = layout.variables().stream()
                .filter(variable -> variable.name().endsWith("button1.onClick")).findFirst().orElseThrow();
        DialogCodec.Variable third = layout.variables().stream()
                .filter(variable -> variable.name().endsWith("button3.onClick")).findFirst().orElseThrow();
        assertEquals("$button1", first.action());
        assertFalse(third.options().visible().initialValue());
    }

    @Test
    void snapshotsDefinitionsAndRejectsInvalidInputs() {
        CustomDialog.Builder builder = CustomDialog.builder("Title").label("First");
        CustomDialog first = builder.build();
        builder.label("Second");
        assertEquals(1, first.elements().size());
        assertThrows(IllegalArgumentException.class, () -> DialogProperty.number(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> DialogProperty.text("x".repeat(5001)));
        assertThrows(IllegalArgumentException.class, () -> CustomDialog.builder("Title")
                .button("same", "First").button("same", "Second").build());
        assertThrows(IllegalArgumentException.class, () -> CustomDialog.builder("Title")
                .slider("Value", DialogProperty.number(11), 0, 10, 1).build());
        assertThrows(IllegalArgumentException.class, () -> CustomDialog.builder("Title")
                .dropdown("Value", DialogProperty.number(1), List.of(new DropdownItem("Only", 2, ""))).build());
    }
}
