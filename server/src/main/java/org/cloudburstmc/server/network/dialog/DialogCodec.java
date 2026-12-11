package org.cloudburstmc.server.network.dialog;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.dialog.*;
import org.cloudburstmc.server.ServerJson;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

@UtilityClass
public class DialogCodec {

    public static Layout encode(Dialog dialog, int instanceId) {
        List<Variable> variables = new ArrayList<>();
        String property = dialog instanceof CustomDialog ? "custom_form_data_" : "message_box_data_";
        String prefix = "minecraft." + property + Integer.toUnsignedString(instanceId) + ".";
        Encoder encoder = new Encoder(prefix, variables);

        encoder.add("title", dialog.title());
        encoder.add("style_id", DialogValue.constant("modalForm"));

        if (dialog instanceof CustomDialog custom) {
            encoder.add("top_close_button_visible", DialogValue.constant(custom.closeButton()));
            encoder.add("layout.length", DialogValue.constant((double) custom.elements().size()));

            for (int index = 0; index < custom.elements().size(); index++) {
                encoder.element("layout[" + index + "].", custom.elements().get(index));
            }

            encoder.add("closeButton.button_visible", DialogValue.constant(custom.closeButton()));
            encoder.add("closeButton.label", DialogValue.translated("gui.close"));

            DialogOptions closeOptions = new DialogOptions(DialogValue.constant(custom.closeButton()), null, null, null);
            encoder.action("closeButton.onClick", "$close", closeOptions);
            encoder.add("closeButton.visible", DialogValue.constant(custom.closeButton()));
        } else if (dialog instanceof MessageDialog message) {
            encoder.add("body", message.body());
            encoder.add("is_horizontal", DialogValue.constant(false));
            encoder.add("is_vertical", DialogValue.constant(true));

            encoder.messageButton(1, message.button1(), true);
            encoder.messageButton(2, message.button2(), true);
            encoder.messageButton(3, DialogValue.constant(""), false);
        }

        String screenId = dialog instanceof CustomDialog ? "minecraft:custom_form" : "minecraft:message_box";
        return new Layout(screenId, List.copyOf(variables));
    }

    public record Layout(String screenId, List<Variable> variables) {
    }

    public record Variable(String name, DialogValue<?> source, boolean writable, Predicate<Object> validator, @Nullable String action, DialogOptions options) {
    }

    private record Encoder(String prefix, List<Variable> variables) {

        private void add(String path, DialogValue<?> value) {
            if (value instanceof DialogValue.Translated(String key)) {
                this.add(path + ".__is_object", DialogValue.constant(true));

                ObjectNode raw = ServerJson.MAPPER.createObjectNode();
                raw.putArray("rawtext").addObject().put("translate", key);
                value = DialogValue.constant(ServerJson.MAPPER.writeValueAsString(raw));
            }

            this.variables.add(new Variable(this.prefix + path, value, false, ignored -> true, null, DialogOptions.DEFAULT));
        }

        private void input(String path, DialogProperty<?> value, Predicate<Object> validator, DialogOptions options) {
            this.variables.add(new Variable(this.prefix + path, value, true, validator, null, options));
        }

        private void action(String path, String action, DialogOptions options) {
            this.variables.add(new Variable(this.prefix + path, DialogValue.constant(0.0), true,
                    value -> value instanceof Double number && Double.isFinite(number) && number >= 0,
                    action, options)
            );
        }

        private void messageButton(int number, DialogValue<String> label, boolean visible) {
            String path = "button" + number + ".";

            this.add(path + "label", label);
            if (visible) {
                this.add(path + "tooltip", DialogValue.constant(""));
            }

            this.action(path + "onClick", "$button" + number, new DialogOptions(DialogValue.constant(visible), null, null, null));
            this.add(path + "visible", DialogValue.constant(visible));
        }

        private void element(String path, DialogElement element) {
            DialogOptions options = element.options();

            switch (element) {
                case DialogElement.Label label -> {
                    this.add(path + "label_visible", DialogValue.constant(true));
                    this.add(path + "text", label.text());
                }
                case DialogElement.Header header -> {
                    this.add(path + "header_visible", DialogValue.constant(true));
                    this.add(path + "text", header.text());
                }
                case DialogElement.Divider ignored -> this.add(path + "divider_visible", DialogValue.constant(true));
                case DialogElement.Spacer ignored -> this.add(path + "spacer_visible", DialogValue.constant(true));
                case DialogElement.Button button -> {
                    this.add(path + "button_visible", DialogValue.constant(true));
                    this.add(path + "label", button.label());
                    this.add(path + "tooltip", options.tooltip());
                    this.action(path + "onClick", button.action(), options);
                }
                case DialogElement.TextField field -> {
                    this.add(path + "textfield_visible", DialogValue.constant(true));
                    this.add(path + "label", field.label());
                    this.input(path + "text", field.value(), value -> value instanceof String, options);
                }
                case DialogElement.Toggle toggle -> {
                    this.add(path + "toggle_visible", DialogValue.constant(true));
                    this.add(path + "label", toggle.label());
                    this.input(path + "toggled", toggle.value(), value -> value instanceof Boolean, options);
                }
                case DialogElement.Dropdown dropdown -> {
                    ArrayNode items = ServerJson.MAPPER.createArrayNode();
                    for (DropdownItem item : dropdown.items()) {
                        items.addObject()
                                .put("label", item.label())
                                .put("value", item.value())
                                .put("description", item.description());
                    }

                    this.add(path + "items.__is_array", DialogValue.constant(true));
                    this.add(path + "items", DialogValue.constant(ServerJson.MAPPER.writeValueAsString(items)));
                    this.add(path + "dropdown_visible", DialogValue.constant(true));
                    this.add(path + "label", dropdown.label());
                    this.input(path + "value", dropdown.value(), value -> value instanceof Double number
                            && dropdown.items().stream().anyMatch(item -> item.value() == number), options);
                }
                case DialogElement.Slider slider -> {
                    this.add(path + "slider_visible", DialogValue.constant(true));
                    this.add(path + "label", slider.label());
                    this.input(path + "value", slider.value(),
                            value -> value instanceof Double number
                                    && Double.isFinite(number)
                                    && number >= slider.min()
                                    && number <= slider.max(),
                            options);

                    this.add(path + "minValue", DialogValue.constant(slider.min()));
                    this.add(path + "maxValue", DialogValue.constant(slider.max()));
                    this.add(path + "step", DialogValue.constant(slider.step()));
                }
            }

            if (element instanceof DialogElement.TextField || element instanceof DialogElement.Toggle
                    || element instanceof DialogElement.Dropdown || element instanceof DialogElement.Slider) {
                this.add(path + "description", options.description());
            }

            if (!(element instanceof DialogElement.Label || element instanceof DialogElement.Header
                    || element instanceof DialogElement.Divider || element instanceof DialogElement.Spacer)) {
                this.add(path + "disabled", options.disabled());
            }

            this.add(path + "visible", options.visible());
        }
    }
}
