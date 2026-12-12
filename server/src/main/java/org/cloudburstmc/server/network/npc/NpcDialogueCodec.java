package org.cloudburstmc.server.network.npc;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.npc.dialogue.NpcDialogue;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueButton;
import org.cloudburstmc.server.ServerJson;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@UtilityClass
public class NpcDialogueCodec {

    private static final int MAX_SCENE_BYTES = 1024 * 1024;
    private static final int COMMAND_VERSION = 57;

    public static String encodeActions(NpcDialogue dialogue) {
        ArrayNode actions = ServerJson.MAPPER.createArrayNode();
        for (NpcDialogueButton button : dialogue.buttons()) {
            actions.add(action(button.text(), 0, button.commands()));
        }

        if (!dialogue.openingCommands().isEmpty()) {
            actions.add(action("", 2, dialogue.openingCommands()));
        }

        if (!dialogue.closingCommands().isEmpty()) {
            actions.add(action("", 1, dialogue.closingCommands()));
        }

        String json = actions.isEmpty() ? "" : ServerJson.MAPPER.writeValueAsString(actions);
        long size = (long) json.getBytes(StandardCharsets.UTF_8).length
                + dialogue.text().getBytes(StandardCharsets.UTF_8).length
                + dialogue.npcName().getBytes(StandardCharsets.UTF_8).length
                + dialogue.sceneName().getBytes(StandardCharsets.UTF_8).length;

        if (size > MAX_SCENE_BYTES) {
            throw new IllegalArgumentException("NPC dialogue exceeds 1 MiB");
        }

        return json;
    }

    public static NpcDialogue decodeActions(String json, NpcDialogue previous) {
        if (json.getBytes(StandardCharsets.UTF_8).length > MAX_SCENE_BYTES) {
            throw new IllegalArgumentException("NPC actions exceed 1 MiB");
        }

        if (json.isEmpty()) {
            return new NpcDialogue(previous.sceneName(), previous.npcName(), previous.text(), List.of(), List.of(), List.of());
        }

        JsonNode root = ServerJson.MAPPER.reader()
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .readTree(json);

        if (root == null || !root.isArray() || root.size() > 8) {
            throw new IllegalArgumentException("NPC actions must be an array with at most eight entries");
        }

        List<NpcDialogueButton> buttons = new ArrayList<>();
        List<String> opening = new ArrayList<>();
        List<String> closing = new ArrayList<>();

        for (JsonNode entry : root) {
            JsonNode mode = entry.get("mode");
            JsonNode type = entry.get("type");
            JsonNode name = entry.get("button_name");
            JsonNode data = entry.get("data");

            if (mode == null || !mode.isIntegralNumber() || !mode.canConvertToInt()
                    || type == null || !type.isIntegralNumber() || !type.canConvertToInt() || type.intValue() != 1
                    || name == null || !name.isString() || data == null || !data.isArray() || data.size() > 64) {
                throw new IllegalArgumentException("Malformed NPC action");
            }

            List<String> commands = new ArrayList<>();
            for (JsonNode command : data) {
                JsonNode line = command.get("cmd_line");
                JsonNode version = command.get("cmd_ver");

                if (line == null || !line.isString() || version == null || !version.isIntegralNumber() || !version.canConvertToInt() || version.intValue() != COMMAND_VERSION) {
                    throw new IllegalArgumentException("Unsupported NPC command entry");
                }

                commands.add(line.stringValue());
            }

            switch (mode.intValue()) {
                case 0 -> buttons.add(new NpcDialogueButton("editor_" + buttons.size(), name.stringValue(), commands));
                case 1 -> closing.addAll(commands);
                case 2 -> opening.addAll(commands);
                default -> throw new IllegalArgumentException("Unknown NPC action mode");
            }
        }

        NpcDialogue result = new NpcDialogue(previous.sceneName(), previous.npcName(), previous.text(), buttons, opening, closing);
        encodeActions(result);

        return result;
    }

    private static ObjectNode action(String name, int mode, List<String> commands) {
        ObjectNode action = ServerJson.MAPPER.createObjectNode()
                .put("button_name", name)
                .put("text", commands.isEmpty() ? "" : String.join("\n", commands) + "\n")
                .put("mode", mode)
                .put("type", 1);

        ArrayNode data = action.putArray("data");
        for (String command : commands) {
            data.addObject().put("cmd_line", command).put("cmd_ver", COMMAND_VERSION);
        }

        return action;
    }
}
