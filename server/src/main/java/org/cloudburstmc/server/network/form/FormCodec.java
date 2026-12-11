package org.cloudburstmc.server.network.form;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.form.*;
import org.cloudburstmc.server.ServerJson;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@UtilityClass
public class FormCodec {

    private static final int MAX_FORM_BYTES = 1024 * 1024;
    private static final int MAX_RESPONSE_BYTES = 64 * 1024;

    public static String encode(Form<?> form) {
        ObjectNode root = ServerJson.MAPPER.createObjectNode();
        root.put("title", form.title());

        switch (form) {
            case SimpleForm simple -> {
                root.put("type", "form");
                root.put("content", simple.content());

                ArrayNode buttons = root.putArray("buttons");
                for (SimpleForm.Button button : simple.buttons()) {
                    ObjectNode entry = buttons.addObject().put("text", button.text());
                    if (button.image() != null) {
                        entry.set("image", image(button.image()));
                    }
                }
            }
            case ModalForm modal -> {
                root.put("type", "modal");
                root.put("content", modal.content());
                root.put("button1", modal.button1());
                root.put("button2", modal.button2());
            }
            case CustomForm custom -> {
                root.put("type", "custom_form");
                if (custom.icon() != null) {
                    root.set("icon", image(custom.icon()));
                }

                ArrayNode content = root.putArray("content");
                for (FormElement element : custom.elements()) {
                    content.add(element(element));
                }
            }
        }

        String json = ServerJson.MAPPER.writeValueAsString(root);
        if (json.getBytes(StandardCharsets.UTF_8).length > MAX_FORM_BYTES) {
            throw new IllegalArgumentException("Form exceeds 1 MiB");
        }

        return json;
    }

    public static JsonNode readResponse(String json) {
        if (json.length() > MAX_RESPONSE_BYTES || json.getBytes(StandardCharsets.UTF_8).length > MAX_RESPONSE_BYTES) {
            throw new IllegalArgumentException("Form response exceeds 64 KiB");
        }

        JsonNode value = ServerJson.MAPPER.reader()
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .readTree(json);
        if (value == null || value.isMissingNode()) {
            throw new IllegalArgumentException("Empty form response");
        }

        return value;
    }

    @SuppressWarnings("unchecked")
    public static <R> R decode(Form<R> form, JsonNode value) {
        Object response = switch (form) {
            case SimpleForm simple -> selection(value, simple.buttons().size());
            case ModalForm ignored -> {
                require(value.isBoolean());
                yield value.booleanValue();
            }
            case CustomForm custom -> customResponse(custom, value);
        };

        return (R) response;
    }

    private static ObjectNode image(FormImage image) {
        return ServerJson.MAPPER.createObjectNode()
                .put("type", image.type().name().toLowerCase(Locale.ROOT))
                .put("data", image.data());
    }

    private static ObjectNode element(FormElement element) {
        ObjectNode node = ServerJson.MAPPER.createObjectNode();
        switch (element) {
            case FormElement.Label label -> node.put("type", "label").put("text", label.text());
            case FormElement.Header header -> node.put("type", "header").put("text", header.text());
            case FormElement.Divider ignored -> node.put("type", "divider").put("text", "");
            case FormElement.Input input -> node.put("type", "input")
                    .put("text", input.text())
                    .put("placeholder", input.placeholder())
                    .put("default", input.defaultValue());
            case FormElement.Toggle toggle -> node.put("type", "toggle")
                    .put("text", toggle.text())
                    .put("default", toggle.defaultValue());
            case FormElement.Dropdown dropdown -> {
                node.put("type", "dropdown")
                        .put("text", dropdown.text())
                        .put("default", dropdown.defaultValue());
                dropdown.options().forEach(node.putArray("options")::add);
            }
            case FormElement.StepSlider slider -> {
                node.put("type", "step_slider")
                        .put("text", slider.text())
                        .put("default", slider.defaultValue());
                slider.steps().forEach(node.putArray("steps")::add);
            }
            case FormElement.Slider slider -> node.put("type", "slider")
                    .put("text", slider.text())
                    .put("min", slider.min())
                    .put("max", slider.max())
                    .put("step", slider.step())
                    .put("default", slider.defaultValue());
        }

        return node;
    }

    private static CustomFormResponse customResponse(CustomForm form, JsonNode value) {
        require(value.isArray() && value.size() == form.elements().size());

        List<Object> values = new ArrayList<>(value.size());
        for (int index = 0; index < value.size(); index++) {
            JsonNode entry = value.get(index);
            Object parsed = switch (form.elements().get(index)) {
                case FormElement.Label ignored -> noInput(entry);
                case FormElement.Header ignored -> noInput(entry);
                case FormElement.Divider ignored -> noInput(entry);
                case FormElement.Input ignored -> {
                    require(entry.isString());
                    yield entry.stringValue();
                }
                case FormElement.Toggle ignored -> {
                    require(entry.isBoolean());
                    yield entry.booleanValue();
                }
                case FormElement.Dropdown dropdown -> selection(entry, dropdown.options().size());
                case FormElement.StepSlider slider -> selection(entry, slider.steps().size());
                case FormElement.Slider slider -> {
                    require(entry.isNumber());
                    float number = entry.floatValue(Float.NaN);
                    require(Float.isFinite(number) && number >= slider.min() && number <= slider.max());
                    yield number;
                }
            };
            values.add(parsed);
        }

        return new CustomFormResponse(values);
    }

    private static Object noInput(JsonNode value) {
        require(value.isNull());
        return null;
    }

    private static int selection(JsonNode value, int size) {
        require(value.isIntegralNumber() && value.canConvertToInt());

        int index = value.intValue();
        require(index >= 0 && index < size);

        return index;
    }

    private static void require(boolean condition) {
        if (!condition) {
            throw new IllegalArgumentException("Response does not match the form");
        }
    }
}
