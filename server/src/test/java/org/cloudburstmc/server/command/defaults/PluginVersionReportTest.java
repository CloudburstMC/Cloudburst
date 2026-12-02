package org.cloudburstmc.server.command.defaults;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import net.kyori.adventure.translation.Translator;
import org.cloudburstmc.api.plugin.PluginContainer;
import org.cloudburstmc.api.plugin.PluginDescription;
import org.cloudburstmc.api.plugin.PluginManager;
import org.cloudburstmc.server.command.CloudConsoleMessageRenderer;
import org.cloudburstmc.server.locale.LocaleManager;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class PluginVersionReportTest {

    private static LocaleManager locale;
    private static final List<Translator> addedSources = new ArrayList<>();

    @BeforeAll
    static void loadActualEnglishTranslations() {
        Set<Translator> previous = new HashSet<>();
        GlobalTranslator.translator().sources().forEach(previous::add);
        locale = LocaleManager.from("locale/cloudburst/languages.json", "locale/cloudburst/texts");
        locale.setLocale(Locale.US);
        GlobalTranslator.translator().sources().forEach(source -> {
            if (!previous.contains(source)) {
                addedSources.add(source);
            }
        });
    }

    @AfterAll
    static void removeTestTranslationSources() {
        addedSources.forEach(GlobalTranslator.translator()::removeSource);
    }

    @Test
    void exactLookupPreservesTheRequestAndNeverEnumeratesOtherPlugins() {
        PluginContainer exact = plugin("Exact Display", Optional.empty(), Optional.empty(), List.of());
        PluginManager manager = InterfaceProxy.create(PluginManager.class, (_, method, arguments) -> {
            assertEquals("getPlugin", method.getName());
            assertEquals("Case Sensitive ID", arguments[0]);
            return Optional.of(exact);
        });

        assertEquals("Exact Display", new PluginVersionReport.Request("Case Sensitive ID").resolve(manager).orElseThrow().name());
    }

    @Test
    void fallbackUsesRootCaseFoldingAndStopsAtTheFirstEncounteredMatch() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            PluginContainer first = plugin("ITEM First", Optional.empty(), Optional.empty(), List.of());
            PluginContainer neverRead = InterfaceProxy.create(PluginContainer.class, (_, method, _) -> {
                throw new AssertionError("Must stop before reading a later match: " + method);
            });
            PluginManager manager = InterfaceProxy.create(PluginManager.class,
                    Map.of("getPlugin", Optional.empty(), "getAllPlugins", List.of(first, neverRead)));

            assertEquals("ITEM First", new PluginVersionReport.Request("item").resolve(manager).orElseThrow().name());
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void absentExactAndSubstringMatchesProduceAnEmptyResult() {
        PluginManager manager = InterfaceProxy.create(PluginManager.class, Map.of("getPlugin", Optional.empty(),
                "getAllPlugins", List.of(plugin("Other", Optional.empty(), Optional.empty(), List.of()))));

        assertTrue(new PluginVersionReport.Request("missing").resolve(manager).isEmpty());
    }

    @Test
    void capturesTheMetadataAndCopiesAuthorsBeforeAnyMessageDelivery() {
        List<String> authors = new ArrayList<>(List.of("Original"));
        PluginContainer plugin = plugin("Snapshot", Optional.of("Original description"),
                Optional.of("https://example.test"), authors);
        PluginManager manager = InterfaceProxy.create(PluginManager.class, Map.of("getPlugin", Optional.of(plugin)));
        PluginVersionReport report = new PluginVersionReport.Request("Snapshot").resolve(manager).orElseThrow();
        authors.add("Later");

        assertEquals(List.of("Original"), report.authors());
        assertThrows(UnsupportedOperationException.class, () -> report.authors().add("Mutation"));
        assertThrows(UnsupportedOperationException.class, () -> report.messages().clear());
        assertEquals(Optional.of("Original description"), report.description());
        assertEquals(Optional.of("https://example.test"), report.website());
    }

    @Test
    void realTranslationsKeepReportOrderAndRenderSingleCharacterArgumentsWithoutPadding() {
        PluginVersionReport report = new PluginVersionReport("P", "1", Optional.of("<red>literal description"),
                Optional.of("U"), List.of("A"));
        List<String> expected = List.of("P version 1", "<red>literal description", "Website: U", "Author: A");

        assertEquals(expected, report.messages().stream()
                .map(PluginVersionReportTest::render)
                .map(PluginVersionReportTest::plain)
                .toList());
        assertEquals(expected, report.messages().stream().map(message -> CloudConsoleMessageRenderer.render(message, locale))
                .map(PluginVersionReportTest::plain).toList());
    }

    @Test
    void zeroAndManyAuthorsKeepTheirExistingLinePresenceAndSeparator() {
        PluginVersionReport noAuthors = new PluginVersionReport("Name", "1", Optional.empty(), Optional.empty(), List.of());
        assertEquals(List.of("Name version 1"), noAuthors.messages().stream().map(PluginVersionReportTest::render)
                .map(PluginVersionReportTest::plain).toList());

        PluginVersionReport many = new PluginVersionReport("Name", "1", Optional.empty(), Optional.empty(),
                List.of("First", "Second", "Third"));
        assertEquals(List.of("Name version 1", "Authors: First, Second, Third"), many.messages().stream()
                .map(PluginVersionReportTest::render).map(PluginVersionReportTest::plain).toList());
    }

    @Test
    void renderedHeaderKeepsGreenNameAndVersionWithWhiteVersionLabel() {
        PluginVersionReport report = new PluginVersionReport("Name", "1", Optional.empty(), Optional.empty(), List.of());
        Component message = report.messages().getFirst();
        List<Span> expected = List.of(new Span("Name", NamedTextColor.DARK_GREEN), new Span(" version ", NamedTextColor.WHITE),
                new Span("1", NamedTextColor.DARK_GREEN));

        assertEquals(expected, spans(render(message)));
        assertEquals(expected, spans(CloudConsoleMessageRenderer.render(message, locale)));
    }

    private static Component render(Component message) {
        return GlobalTranslator.render(message, Locale.US);
    }

    private static String plain(Component message) {
        return PlainTextComponentSerializer.plainText().serialize(message);
    }

    static PluginContainer plugin(String name, Optional<String> description, Optional<String> website, List<String> authors) {
        PluginDescription metadata = InterfaceProxy.create(PluginDescription.class, Map.of("getName", name, "getVersion", "1",
                "getDescription", description, "getUrl", website, "getAuthors", authors));
        return InterfaceProxy.create(PluginContainer.class, Map.of("getDescription", metadata));
    }

    private static List<Span> spans(Component message) {
        List<Span> spans = new ArrayList<>();
        collectSpans(message, null, spans);
        return spans;
    }

    private static void collectSpans(Component component, TextColor inherited, List<Span> spans) {
        TextColor color = component.color() == null ? inherited : component.color();
        if (component instanceof TextComponent text && !text.content().isEmpty()) {
            if (!spans.isEmpty() && java.util.Objects.equals(spans.getLast().color(), color)) {
                Span previous = spans.removeLast();
                spans.add(new Span(previous.text() + text.content(), color));
            } else {
                spans.add(new Span(text.content(), color));
            }
        }

        component.children().forEach(child -> collectSpans(child, color, spans));
    }

    private record Span(String text, TextColor color) {
    }
}
