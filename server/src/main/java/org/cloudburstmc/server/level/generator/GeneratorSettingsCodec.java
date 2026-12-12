package org.cloudburstmc.server.level.generator;

import lombok.experimental.UtilityClass;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.Objects;

@UtilityClass
public class GeneratorSettingsCodec {

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    public static String encode(Object settings) {
        JsonNode node = MAPPER.valueToTree(Objects.requireNonNull(settings, "settings"));
        return MAPPER.writeValueAsString(requireObject(node));
    }

    public static <T> T decode(String options, Class<T> type) {
        JsonNode node = MAPPER.readTree(options == null || options.isBlank() ? "{}" : options);
        return MAPPER.treeToValue(requireObject(node), type);
    }

    private static JsonNode requireObject(JsonNode node) {
        if (node == null || !node.isObject()) {
            throw new IllegalArgumentException("Generator settings must be a JSON object");
        }

        return node;
    }
}
