package org.cloudburstmc.server.configuration;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.server.configuration.codec.ConfigurationNumbers;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Reads settings sections into records, taking defaults for missing values.
 */
@UtilityClass
public class RecordSettings {

    public static <T extends Record> T decode(Class<T> type, Map<String, Object> input, T defaults, boolean textValues) {
        RecordComponent[] components = type.getRecordComponents();
        Map<String, Object> remaining = new HashMap<>(input);
        Object[] arguments = new Object[components.length];
        try {
            for (int index = 0; index < components.length; index++) {
                RecordComponent component = components[index];
                String key = key(component);
                arguments[index] = remaining.containsKey(key)
                        ? convert(component.getType(), key, remaining.remove(key), textValues)
                        : component.getAccessor().invoke(defaults);
            }

            if (!remaining.isEmpty()) {
                throw new IllegalArgumentException("Unknown settings: " + remaining.keySet());
            }

            Class<?>[] parameters = new Class<?>[components.length];
            for (int index = 0; index < components.length; index++) {
                parameters[index] = components[index].getType();
            }

            return type.getDeclaredConstructor(parameters).newInstance(arguments);
        } catch (InvocationTargetException failure) {
            throw new IllegalArgumentException("Unable to construct " + type.getSimpleName(), failure.getCause());
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Unable to decode " + type.getSimpleName(), failure);
        }
    }

    @SuppressWarnings("unchecked")
    public static <T extends Record> T replacing(T original, String key, Object value) {
        return decode((Class<T>) original.getClass(), Collections.singletonMap(key, value), original, false);
    }

    public static Set<String> keys(Class<? extends Record> type) {
        return Arrays.stream(type.getRecordComponents())
                .map(RecordSettings::key)
                .collect(Collectors.toUnmodifiableSet());
    }

    private static String key(RecordComponent component) {
        return component.getName().replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase(Locale.ROOT);
    }

    private static Object convert(Class<?> type, String key, Object value, boolean textValues) {
        return switch (value) {
            case null -> throw new IllegalArgumentException(key + " must not be null");
            case String text when type == String.class -> text;
            case List<?> entries when type == List.class -> stringList(key, entries);
            case Boolean flag when type == boolean.class -> flag;
            case String text when type == boolean.class && textValues -> textBoolean(type, key, text);
            case Object number when type == int.class -> ConfigurationNumbers.integer(number(key, number, textValues), key);
            case Object number when type == long.class -> ConfigurationNumbers.longValue(number(key, number, textValues), key);
            default -> throw mismatch(type, key, value);
        };
    }

    private static List<?> stringList(String key, List<?> entries) {
        if (entries.stream().allMatch(entry -> entry == null || entry instanceof String)) {
            return entries;
        }

        throw new IllegalArgumentException(key + " must contain strings: " + entries);
    }

    private static boolean textBoolean(Class<?> type, String key, String text) {
        String token = text.trim();
        if (token.equalsIgnoreCase("true")) {
            return true;
        }

        if (token.equalsIgnoreCase("false")) {
            return false;
        }

        throw mismatch(type, key, text);
    }

    private static Object number(String key, Object value, boolean textValues) {
        if (!textValues || !(value instanceof String text)) {
            return value;
        }

        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException failure) {
            throw new IllegalArgumentException(key + " must be a whole number: " + value, failure);
        }
    }

    private static IllegalArgumentException mismatch(Class<?> type, String key, Object value) {
        return new IllegalArgumentException(key + " must be a " + type.getSimpleName() + ": " + value);
    }
}
