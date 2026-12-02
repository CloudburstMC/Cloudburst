package org.cloudburstmc.server.command.defaults;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.cloudburstmc.api.plugin.PluginContainer;
import org.cloudburstmc.api.plugin.PluginDescription;
import org.cloudburstmc.api.plugin.PluginManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The details of one plugin shown by the version command.
 */
public record PluginVersionReport(String name, String version, Optional<String> description, Optional<String> website, List<String> authors) {

    public PluginVersionReport {
        authors = List.copyOf(authors);
    }

    private static PluginVersionReport capture(PluginDescription metadata) {
        return new PluginVersionReport(metadata.getName(), metadata.getVersion(), metadata.getDescription(), metadata.getUrl(), metadata.getAuthors());
    }

    public List<Component> messages() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("cloudburst.command.version.plugin", NamedTextColor.WHITE,
                Component.text(this.name, NamedTextColor.DARK_GREEN),
                Component.text(this.version, NamedTextColor.DARK_GREEN))
        );

        this.description.map(Component::text).ifPresent(lines::add);
        this.website.map(url -> Component.translatable("cloudburst.command.version.website", Component.text(url))).ifPresent(lines::add);

        if (!this.authors.isEmpty()) {
            String key = this.authors.size() == 1 ? "cloudburst.command.version.author" : "cloudburst.command.version.authors";
            lines.add(Component.translatable(key, Component.text(String.join(", ", this.authors))));
        }

        return List.copyOf(lines);
    }

    public record Request(String pluginName) {

        Optional<PluginVersionReport> resolve(PluginManager plugins) {
            Optional<PluginContainer> exact = plugins.getPlugin(this.pluginName);
            if (exact.isPresent()) {
                return exact.map(plugin -> capture(plugin.getDescription()));
            }

            String fragment = this.pluginName.toLowerCase(Locale.ROOT);
            return plugins.getAllPlugins().stream()
                    .map(PluginContainer::getDescription)
                    .filter(candidate -> candidate.getName().toLowerCase(Locale.ROOT).contains(fragment))
                    .findFirst()
                    .map(PluginVersionReport::capture);
        }
    }
}
