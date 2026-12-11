package org.cloudburstmc.server.network.form;

import org.cloudburstmc.api.form.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FormCodecTest {

    @Test
    void encodesEscapedTextAndButtonImages() {
        SimpleForm form = SimpleForm.builder("A \"title\"").content("First\nSecond")
                .button("Diamond", new FormImage(FormImage.Type.PATH, "textures/items/diamond"))
                .button("Back").build();
        JsonNode json = FormCodec.readResponse(FormCodec.encode(form));
        assertEquals("form", json.get("type").stringValue());
        assertEquals(form.title(), json.get("title").stringValue());
        assertEquals(form.content(), json.get("content").stringValue());
        assertEquals("path", json.get("buttons").get(0).get("image").get("type").stringValue());
        assertFalse(json.get("buttons").get(1).has("image"));
    }

    @Test
    void validatesSimpleAndModalResponseTypes() {
        SimpleForm simple = SimpleForm.builder("Select").button("One").build();
        assertEquals(0, FormCodec.decode(simple, FormCodec.readResponse("0\n")));
        for (String invalid : List.of("-1", "1", "0.0", "true", "\"0\"", "4294967296")) {
            assertThrows(IllegalArgumentException.class, () -> FormCodec.decode(simple, FormCodec.readResponse(invalid)));
        }
        ModalForm modal = new ModalForm("Question", "Continue?", "Yes", "No");
        assertFalse(FormCodec.decode(modal, FormCodec.readResponse("false")));
        assertThrows(IllegalArgumentException.class, () -> FormCodec.decode(modal, FormCodec.readResponse("0")));
    }

    @Test
    void customResponsesPreserveElementIndexesAndTypes() {
        CustomForm form = CustomForm.builder("Options").header("Settings").label("Description").divider()
                .input("Name", "Name", "Alex").toggle("Enabled", false)
                .dropdown("Colour", List.of("Red", "Green"), 0)
                .stepSlider("Mode", List.of("Low", "High"), 1)
                .slider("Amount", 0, 10, 0.5f, 5).build();
        CustomFormResponse response = FormCodec.decode(form,
                FormCodec.readResponse("[null,null,null,\"Alex\",true,1,0,2.5]"));
        assertNull(response.values().getFirst());
        assertEquals("Alex", response.input(3));
        assertTrue(response.toggle(4));
        assertEquals(1, response.selection(5));
        assertEquals(0, response.selection(6));
        assertEquals(2.5f, response.slider(7));
        assertThrows(UnsupportedOperationException.class, response.values().iterator()::remove);
        JsonNode json = FormCodec.readResponse(FormCodec.encode(form));
        assertEquals("custom_form", json.get("type").stringValue());
        assertEquals("step_slider", json.get("content").get(6).get("type").stringValue());
        JsonNode content = json.get("content");
        assertEquals("", content.get(2).get("text").stringValue());
        for (JsonNode element : content) {
            assertTrue(element.has("text") && element.get("text").isString());
        }
    }

    @Test
    void rejectsMalformedCustomResponsesAndTrailingJson() {
        CustomForm form = CustomForm.builder("Options").toggle("Enabled", true)
                .dropdown("Mode", List.of("One", "Two"), 0).slider("Amount", 0, 10, 1, 0).build();
        for (String invalid : List.of("[]", "{}", "[1,0,1]", "[true,2,1]", "[true,0,11]",
                "[true,0,1e100]", "[true,0,-1e100]", "[true,0,1,null]")) {
            assertThrows(IllegalArgumentException.class, () -> FormCodec.decode(form, FormCodec.readResponse(invalid)));
        }
        assertThrows(RuntimeException.class, () -> FormCodec.readResponse("true false"));
        assertThrows(RuntimeException.class, () -> FormCodec.readResponse("["));
        assertThrows(IllegalArgumentException.class, () -> FormCodec.readResponse(" ".repeat(65537)));
    }

    @Test
    void definitionsAreSnapshotsAndRejectInvalidDefaults() {
        List<String> options = new ArrayList<>(List.of("One", "Two"));
        FormElement.Dropdown dropdown = new FormElement.Dropdown("Mode", options, 1);
        options.clear();
        assertEquals(List.of("One", "Two"), dropdown.options());
        SimpleForm.Builder builder = SimpleForm.builder("Menu").button("First");
        SimpleForm first = builder.build();
        builder.button("Second");
        assertEquals(1, first.buttons().size());
        assertThrows(IllegalArgumentException.class, () -> new FormElement.Dropdown("Mode", List.of(), 0));
        assertThrows(IllegalArgumentException.class, () -> new FormElement.StepSlider("Mode", List.of("One"), 1));
        assertThrows(IllegalArgumentException.class, () -> new FormElement.Slider("Value", 0, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new FormElement.Slider("Value", 0, 1, 1, Float.NaN));
    }
}
