package org.cloudburstmc.example.npc;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import jakarta.inject.Inject;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.Server;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.misc.Npc;
import org.cloudburstmc.api.event.Listener;
import org.cloudburstmc.api.event.npc.dialogue.NpcDialogueActionEvent;
import org.cloudburstmc.api.event.npc.dialogue.NpcDialogueOpenEvent;
import org.cloudburstmc.api.event.server.CommandRegistrationEvent;
import org.cloudburstmc.api.event.server.ServerShutdownEvent;
import org.cloudburstmc.api.event.server.ServerTickEndEvent;
import org.cloudburstmc.api.form.SimpleForm;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.npc.dialogue.NpcDialogue;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueSession;
import org.cloudburstmc.api.player.GameMode;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.plugin.Plugin;
import org.cloudburstmc.api.plugin.PluginDescription;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

@Plugin(id = "npcdialoguetest", name = "NPC Dialogue Test", version = "1.0.0",
        description = "NPC dialogue lifecycle and shared-viewer tests")
public final class NpcDialogueTestPlugin {

    private static final ResourceBundle TEXT = ResourceBundle.getBundle("npc-dialogue-test", Locale.ROOT);
    private static final Logger LOGGER = LoggerFactory.getLogger(NpcDialogueTestPlugin.class);

    private final Server server;
    private final PluginDescription description;
    private final Set<UUID> cancelled = new HashSet<>();
    private final Map<UUID, PendingAction> pending = new HashMap<>();
    private final Set<NpcDialogueSession> observed = Collections.newSetFromMap(new WeakHashMap<>());
    private final NpcDialogue main = NpcDialogue.builder("npc_test:main", text("main.title"))
            .text(text("main.text"))
            .button("next", text("main.next"))
            .button("finish", text("main.finish"))
            .build();
    private final NpcDialogue next = NpcDialogue.builder("npc_test:next", text("next.title"))
            .text(text("next.text"))
            .button("back", text("next.back"))
            .build();
    private final NpcDialogue empty = NpcDialogue.builder("npc_test:empty", text("empty.title"))
            .text(text("empty.text"))
            .build();
    private final NpcDialogue six = sixButtons();

    private Npc npc;

    @Inject
    public NpcDialogueTestPlugin(Server server, PluginDescription description) {
        this.server = server;
        this.description = description;
    }

    @Listener
    public void onCommands(CommandRegistrationEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> command = Commands.literal("nt")
                .requires(Commands.requiresPermission("cloudburst.command.gamemode"))
                .executes(context -> {
                    context.getSource().sender().sendMessage(Component.text(text("command.help")));
                    return 1;
                });

        for (String mode : List.of("spawn", "open", "six", "empty", "shared", "replace", "autoclose",
                "despawn", "cancel", "busy", "close", "remove", "editor", "native", "lock")) {
            command.then(Commands.literal(mode).executes(context -> {
                this.execute(context.getSource().playerOrThrow(), mode);
                return 1;
            }));
        }

        event.getRegistrar().register(this.description, command.build(), text("command.description"));
    }

    @Listener
    public void onOpen(NpcDialogueOpenEvent event) {
        if (event.getSession().getNpc() != this.npc) {
            return;
        }

        this.observe(event.getSession());
        if (this.cancelled.remove(event.getPlayer().getServerId())) {
            event.cancellation().cancel();
        }
    }

    @Listener
    public void onAction(NpcDialogueActionEvent event) {
        NpcDialogueSession session = event.getSession();
        if (session.getNpc() != this.npc) {
            return;
        }

        Player player = event.getPlayer();
        String action = event.getButton().id();
        message(player, "action", action);
        switch (action) {
            case "next" -> this.show(player, this.next);
            case "back" -> this.show(player, this.main);
            default -> {}
        }
    }

    @Listener
    public void onTick(ServerTickEndEvent event) {
        List<PendingAction> ready = new ArrayList<>();
        this.pending.values().removeIf(action -> {
            if (action.session().isClosed()) {
                return true;
            }
            if (event.getTickNumber() >= action.tick()) {
                ready.add(action);
                return true;
            }
            return false;
        });

        for (PendingAction action : ready) {
            Player player = action.session().getPlayer();
            if (!player.isConnected() || player.getOpenNpcDialogue() != action.session()) {
                continue;
            }

            switch (action.mode()) {
                case "replace" -> this.show(player, this.next);
                case "autoclose" -> action.session().close();
                case "despawn" -> this.removeNpc();
                default -> throw new IllegalStateException("Unknown timed test: " + action.mode());
            }
        }
    }

    @Listener
    public void onShutdown(ServerShutdownEvent event) {
        this.removeNpc();
    }

    private void execute(Player player, String mode) {
        switch (mode) {
            case "spawn" -> {
                this.removeNpc();
                Npc created = this.server.getEntityRegistry().create(EntityTypes.NPC,
                        Location.from(player.getPosition().add(2, 0, 0), player.getLevel()));
                created.customName(Component.text(text("npc.name")));
                created.setCustomNameVisible(true);
                created.setDialogue(this.main);

                if (created.spawn()) {
                    this.npc = created;
                    message(player, "npc.spawned");
                } else {
                    created.close();
                    message(player, "npc.failed");
                }
            }
            case "remove" -> {
                this.removeNpc();
                message(player, "npc.removed");
            }
            case "close" -> {
                NpcDialogueSession session = player.getOpenNpcDialogue();
                if (session != null && session.getNpc() == this.npc) {
                    session.close();
                }
            }
            default -> this.open(player, mode);
        }
    }

    private void open(Player player, String mode) {
        Npc entity = this.npc;
        if (entity == null || !entity.isValid()) {
            message(player, "npc.missing");
            return;
        }
        if (!entity.getViewers().contains(player) || entity.getLevel() != player.getLevel()) {
            message(player, "npc.notvisible");
            return;
        }

        switch (mode) {
            case "open" -> this.show(player, this.main);
            case "editor" -> {
                if (player.getGameMode() != GameMode.CREATIVE || !player.isOp()) {
                    message(player, "editor.requires");
                    return;
                }
                entity.setEditable(true);
                if (entity.getDialogue() == this.main) {
                    entity.setDialogue(NpcDialogue.builder("npc_test:native", text("main.title"))
                            .text(text("editor.body"))
                            .commandButton("reward", text("editor.reward"), List.of("give @initiator diamond 1"))
                            .build());
                }
                if (!player.openNpcEditor(entity)) {
                    message(player, "editor.failed");
                }
            }
            case "native" -> {
                NpcDialogue dialogue = entity.getDialogue();
                if (dialogue != null) {
                    this.show(player, dialogue);
                }
            }
            case "lock" -> {
                entity.setEditable(false);
                message(player, "editor.locked");
            }
            case "six" -> this.show(player, this.six);
            case "empty" -> this.show(player, this.empty);
            case "shared" -> {
                int count = 0;
                for (Player viewer : entity.getViewers()) {
                    this.show(viewer, this.main);
                    count++;
                }
                message(player, "shared", count);
            }
            case "cancel" -> {
                this.cancelled.add(player.getServerId());
                message(player, "cancelled");
                try {
                    this.show(player, this.main);
                } finally {
                    this.cancelled.remove(player.getServerId());
                }
            }
            case "busy" -> {
                player.showForm(SimpleForm.builder(text("busy.title"))
                        .content(text("busy.text")).button(text("busy.button")).build());
                this.show(player, this.main);
            }
            case "replace", "autoclose", "despawn" -> {
                NpcDialogueSession session = this.show(player, this.main);
                if (!session.isClosed()) {
                    this.pending.put(player.getServerId(), new PendingAction(session, this.server.getTick() + 40, mode));
                    message(player, "timed");
                }
            }
            default -> message(player, "command.help");
        }
    }

    private NpcDialogueSession show(Player player, NpcDialogue dialogue) {
        NpcDialogueSession session = player.showNpcDialogue(this.npc, dialogue);
        this.observe(session);
        return session;
    }

    private void observe(NpcDialogueSession session) {
        if (!this.observed.add(session)) {
            return;
        }

        Player player = session.getPlayer();
        NpcDialogue dialogue = session.getDialogue();
        session.result().thenAccept(result -> {
            String button = result.button() == null ? "-" : result.button().id();
            LOGGER.info("NPC dialogue: player={}, scene={}, reason={}, button={}",
                    player.getName(), dialogue.sceneName(), result.reason(), button);
            if (player.isConnected()) {
                message(player, "result", dialogue.sceneName(), result.reason(), button);
            }
        });
    }

    private void removeNpc() {
        this.pending.clear();
        this.cancelled.clear();
        Npc entity = this.npc;
        this.npc = null;
        if (entity != null && !entity.isClosed()) {
            entity.close();
        }
    }

    private static NpcDialogue sixButtons() {
        NpcDialogue.Builder builder = NpcDialogue.builder("npc_test:six", text("six.title"))
                .text(text("six.text"));
        for (int number = 1; number <= 6; number++) {
            builder.button("button_" + number, text("six.button", number));
        }
        return builder.build();
    }

    private static void message(Player player, String key, Object... arguments) {
        player.sendMessage(Component.text(text(key, arguments)));
    }

    private static String text(String key, Object... arguments) {
        return TEXT.getString(key).formatted(arguments);
    }

    private record PendingAction(NpcDialogueSession session, int tick, String mode) {}
}
