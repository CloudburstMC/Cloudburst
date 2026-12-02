package org.cloudburstmc.server.command;

import lombok.experimental.UtilityClass;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.cloudburstmc.server.locale.LocaleManager;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders components for the plain-text server console.
 */
@UtilityClass
public class CloudConsoleMessageRenderer {
    private static final PlainTextComponentSerializer PLAIN_TEXT_SERIALIZER = PlainTextComponentSerializer.plainText();
    /**
     * A format specifier: optional argument index, flags, width, precision, then the conversion.
     */
    private static final Pattern SPECIFIER = Pattern.compile("%(\\d+\\$)?([-#+ 0,(<]*)(\\d+)?(\\.\\d+)?([tT]?[a-zA-Z%])");

    public Component render(Component message, LocaleManager localeManager) {
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(localeManager, "localeManager");

        if (!(message instanceof TranslatableComponent translation)) {
            return GlobalTranslator.render(message, locale(localeManager));
        }

        String pattern = localeManager.get(translation.key());
        if (pattern == null) {
            pattern = translation.fallback();
        }

        if (pattern == null) {
            return GlobalTranslator.render(message, locale(localeManager));
        }

        try {
            TextComponent.Builder rendered = Component.text().style(translation.style());
            appendFormatted(rendered, pattern, translation.arguments(), localeManager);
            for (Component child : translation.children()) {
                rendered.append(render(child, localeManager));
            }

            return rendered.build();
        } catch (IllegalFormatException ignored) {
            return GlobalTranslator.render(message, locale(localeManager));
        }
    }

    /**
     * Appends the pattern with each argument in place, keeping the style of component arguments.
     */
    private void appendFormatted(TextComponent.Builder builder, String pattern, List<TranslationArgument> arguments,
                                 LocaleManager localeManager) {
        Locale locale = locale(localeManager);
        Matcher matcher = SPECIFIER.matcher(pattern);
        StringBuilder literal = new StringBuilder();
        int implicitIndex = 0;
        int end = 0;
        while (matcher.find()) {
            literal.append(pattern, end, matcher.start());
            end = matcher.end();
            String conversion = matcher.group(5);
            if (conversion.equals("%") || conversion.equals("n")) {
                literal.append(String.format(locale, matcher.group()));
                continue;
            }

            int index = matcher.group(1) != null
                    ? Integer.parseInt(matcher.group(1).substring(0, matcher.group(1).length() - 1)) - 1
                    : implicitIndex++;
            if (index < 0 || index >= arguments.size()) {
                throw new MissingFormatArgumentException(matcher.group());
            }

            Object value = arguments.get(index).value();
            boolean plainString = conversion.equals("s") && matcher.group(2).isEmpty()
                    && matcher.group(3) == null && matcher.group(4) == null;
            if (value instanceof Component component && plainString) {
                flush(builder, literal);
                builder.append(render(component, localeManager));
                continue;
            }

            Object formatted = value instanceof Component component
                    ? PLAIN_TEXT_SERIALIZER.serialize(render(component, localeManager))
                    : value;
            String specifier = "%" + matcher.group(2) + Objects.toString(matcher.group(3), "")
                    + Objects.toString(matcher.group(4), "") + conversion;
            literal.append(String.format(locale, specifier, formatted));
        }

        literal.append(pattern, end, pattern.length());
        flush(builder, literal);
    }

    private void flush(TextComponent.Builder builder, StringBuilder literal) {
        if (!literal.isEmpty()) {
            builder.append(Component.text(literal.toString()));
            literal.setLength(0);
        }
    }

    private Locale locale(LocaleManager localeManager) {
        return Objects.requireNonNullElse(localeManager.getLocale(), LocaleManager.FALLBACK_LOCALE);
    }
}
