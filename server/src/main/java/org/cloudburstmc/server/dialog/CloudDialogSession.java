package org.cloudburstmc.server.dialog;

import lombok.Getter;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.dialog.*;
import org.cloudburstmc.api.event.dialog.DialogActionEvent;
import org.cloudburstmc.api.event.dialog.DialogCloseEvent;
import org.cloudburstmc.api.event.dialog.DialogValueChangeEvent;
import org.cloudburstmc.protocol.bedrock.data.datastore.DataStoreChange;
import org.cloudburstmc.protocol.bedrock.data.datastore.DataStoreRemoval;
import org.cloudburstmc.protocol.bedrock.data.datastore.DataStoreUpdate;
import org.cloudburstmc.protocol.bedrock.packet.ClientboundDataDrivenUICloseScreenPacket;
import org.cloudburstmc.protocol.bedrock.packet.ClientboundDataDrivenUIShowScreenPacket;
import org.cloudburstmc.protocol.bedrock.packet.ClientboundDataStorePacket;
import org.cloudburstmc.protocol.bedrock.packet.ServerboundDataDrivenScreenClosedPacket;
import org.cloudburstmc.server.network.dialog.DialogCodec;
import org.cloudburstmc.server.player.CloudPlayer;

import java.nio.charset.StandardCharsets;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;

public final class CloudDialogSession implements DialogSession {

    private final CloudPlayer player;
    private final Dialog dialog;

    @Getter
    private final int id;

    private final DialogCodec.Layout layout;
    private final Consumer<CloudDialogSession> onClosed;

    private final Map<String, Entry> variables = new LinkedHashMap<>();
    private final Map<DialogProperty<?>, Object> values = new IdentityHashMap<>();
    private final Map<DialogProperty<?>, Long> revisions = new IdentityHashMap<>();
    private final CompletableFuture<DialogResult> result = new CompletableFuture<>();

    private boolean sent;
    private boolean sending;
    private boolean dataSent;
    private boolean closed;
    private @Nullable Integer selection;

    public CloudDialogSession(CloudPlayer player, Dialog dialog, int id, Consumer<CloudDialogSession> onClosed) {
        this.player = player;
        this.dialog = Objects.requireNonNull(dialog);
        this.id = id;
        this.onClosed = onClosed;
        this.layout = DialogCodec.encode(dialog, id);

        int bytes = 0;
        for (DialogCodec.Variable variable : this.layout.variables()) {
            Object value = variable.source().initialValue();
            this.variables.put(variable.name(), new Entry(variable, value));
            bytes += variable.name().getBytes(StandardCharsets.UTF_8).length + (value instanceof String text ? text.getBytes(StandardCharsets.UTF_8).length : 8) + 16;

            if (variable.source() instanceof DialogProperty<?> property) {
                this.values.put(property, value);
                this.revisions.put(property, 0L);
            }
        }

        if (bytes > 1024 * 1024) {
            throw new IllegalArgumentException("DDUI dialog data exceeds 1 MiB");
        }
    }

    @Override
    public CloudPlayer getPlayer() {
        return this.player;
    }

    @Override
    public Dialog getDialog() {
        return this.dialog;
    }

    @Override
    public boolean isClosed() {
        this.checkThread();
        return this.closed;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(DialogProperty<T> property) {
        this.checkThread();

        if (!this.values.containsKey(property)) {
            throw new IllegalArgumentException("Property is not used by this dialog");
        }

        return (T) this.values.get(property);
    }

    @Override
    public <T> void set(DialogProperty<T> property, T value) {
        this.checkThread();
        this.ensureOpen();
        this.get(property);

        if (this.isInvalidValue(property, value)) {
            throw new IllegalArgumentException("Value does not satisfy the property's controls");
        }

        this.apply(property, value, null);
    }

    @Override
    public CompletionStage<DialogResult> result() {
        return this.result.minimalCompletionStage();
    }

    @Override
    public boolean close() {
        this.checkThread();

        if (this.closed) {
            return false;
        }

        this.finish(DialogCloseReason.SERVER_CLOSED, true, true);
        return true;
    }

    public void send() {
        if (this.sent || this.sending || this.closed) {
            return;
        }

        ClientboundDataStorePacket data = new ClientboundDataStorePacket();
        for (Entry entry : this.variables.values()) {
            data.getUpdates().add(this.change(entry));
        }

        this.sending = true;
        try {
            if (!this.player.sendPacket(data, () -> !this.closed)) {
                this.finish(DialogCloseReason.CANCELLED, true);
                return;
            }
            this.dataSent = true;

            ClientboundDataDrivenUIShowScreenPacket packet = new ClientboundDataDrivenUIShowScreenPacket();
            packet.setScreenId(this.layout.screenId());
            packet.setFormId(this.id);
            packet.setDataInstanceId(this.id);
            if (this.player.sendPacket(packet, () -> !this.closed)) {
                this.sent = true;
            } else {
                this.finish(DialogCloseReason.CANCELLED, true);
            }
        } finally {
            this.sending = false;
        }
    }

    public void handleUpdate(DataStoreUpdate update) {
        if (!this.sent || this.closed || update == null) {
            return;
        }

        Entry entry = this.variables.get(update.getDataStoreName());
        if (entry == null) {
            return;
        }

        long count = Integer.toUnsignedLong(update.getUpdateCount());
        if (count <= entry.count) {
            this.restore(entry);
            return;
        }

        if (count != entry.count + 1 || count >= 0xffff_fffeL) {
            this.close();
            return;
        }

        entry.count = count;

        Object value = update.getData();
        DialogOptions options = entry.variable.options();
        if (!entry.variable.writable()
                || isInvalidPrimitive(value)
                || !entry.value.getClass().isInstance(value)
                || !entry.variable.validator().test(value)
                || !this.resolve(options.visible())
                || this.resolve(options.disabled())) {
            this.restore(entry);
            return;
        }

        String action = entry.variable.action();
        if (action != null) {
            if (!(value instanceof Double number) || number != (double) entry.value + 1) {
                this.restore(entry);
                return;
            }

            entry.value = value;

            if (action.equals("$button1") || action.equals("$button2")) {
                this.selection = action.equals("$button1") ? 1 : 2;
            } else if (!action.startsWith("$")) {
                this.player.getServer().getEventManager().fire(new DialogActionEvent(this, action));
            }

            return;
        }

        if (entry.variable.source() instanceof DialogProperty<?> property) {
            this.edit(property, entry, value);
        }
    }

    public void handleClose(ServerboundDataDrivenScreenClosedPacket packet) {
        if (!this.sent || this.closed || packet.getCloseReason() == null) {
            return;
        }

        DialogCloseReason reason = switch (packet.getCloseReason()) {
            case PROGRAMMATIC_CLOSE -> DialogCloseReason.SERVER_CLOSED;
            case PROGRAMMATIC_CLOSE_ALL -> DialogCloseReason.SERVER_CLOSED_ALL;
            case CLIENT_CANCELED -> DialogCloseReason.USER_CLOSED;
            case USER_BUSY -> DialogCloseReason.USER_BUSY;
            case INVALID_FORM -> DialogCloseReason.INVALID_SCREEN;
        };

        this.finish(reason, true);
    }

    public void finish(DialogCloseReason reason, boolean events) {
        this.finish(reason, events, false);
    }

    private void finish(DialogCloseReason reason, boolean events, boolean closeClient) {
        if (this.closed) {
            return;
        }

        this.closed = true;
        this.onClosed.accept(this);

        DialogResult value = new DialogResult(reason, this.selection);
        try {
            if (closeClient && this.sent && this.player.isConnected()) {
                ClientboundDataDrivenUICloseScreenPacket packet = new ClientboundDataDrivenUICloseScreenPacket();
                packet.setFormId(this.id);
                this.player.sendPacket(packet);
            }

            if (this.dataSent && this.player.isConnected()) {
                ClientboundDataStorePacket packet = new ClientboundDataStorePacket();
                for (String name : this.variables.keySet()) {
                    DataStoreRemoval removal = new DataStoreRemoval();
                    removal.setDataStoreName(name);
                    packet.getUpdates().add(removal);
                }
                this.player.sendPacket(packet);
            }
        } finally {
            try {
                if (events) {
                    this.player.getServer().getEventManager().fire(new DialogCloseEvent(this, value));
                }
            } finally {
                this.result.complete(value);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private <T> void edit(DialogProperty<T> property, Entry entry, Object value) {
        if (this.isInvalidValue(property, value)) {
            this.restore(entry);
            return;
        }

        T previous = this.get(property);
        long revision = this.revisions.get(property);

        DialogValueChangeEvent<T> event = new DialogValueChangeEvent<>(this, property, previous, (T) value);
        this.player.getServer().getEventManager().fire(event);

        if (this.closed) {
            return;
        }

        // A listener may have written this property while processing the edit.
        if (event.cancellation().isCancelled() || revision != this.revisions.get(property)) {
            this.restore(entry);
            return;
        }

        entry.value = value;
        this.apply(property, value, entry);
    }

    private boolean isInvalidValue(DialogProperty<?> property, Object value) {
        if (isInvalidPrimitive(value) || !property.initialValue().getClass().isInstance(value)) {
            return true;
        }

        return this.variables.values().stream()
                .filter(entry -> entry.variable.source() == property)
                .anyMatch(entry -> !entry.variable.validator().test(value));
    }

    private void apply(DialogProperty<?> property, Object value, @Nullable Entry origin) {
        this.values.put(property, value);
        this.revisions.merge(property, 1L, Long::sum);

        ClientboundDataStorePacket packet = new ClientboundDataStorePacket();
        for (Entry entry : this.variables.values()) {
            if (entry != origin && entry.variable.source() == property && !Objects.equals(entry.value, value)) {
                entry.value = value;

                if (this.sent) {
                    packet.getUpdates().add(this.change(entry));
                }
            }
        }

        if (!packet.getUpdates().isEmpty()) {
            this.player.sendPacket(packet, () -> !this.closed);
        }
    }

    private void restore(Entry entry) {
        ClientboundDataStorePacket packet = new ClientboundDataStorePacket();
        packet.getUpdates().add(this.change(entry));
        this.player.sendPacket(packet, () -> !this.closed);
    }

    private DataStoreChange change(Entry entry) {
        if (entry.count >= 0xffff_fffdL) {
            throw new IllegalStateException("DDUI variable update counter exhausted");
        }

        DataStoreChange change = new DataStoreChange();
        change.setDataStoreName(entry.variable.name());
        change.setUpdateCount((int) ++entry.count);
        change.setNewValue(entry.value);
        return change;
    }

    @SuppressWarnings("unchecked")
    private <T> T resolve(DialogValue<T> value) {
        return value instanceof DialogProperty<?> property ? (T) this.values.get(property) : value.initialValue();
    }

    private static boolean isInvalidPrimitive(Object value) {
        return switch (value) {
            case Boolean _ -> false;
            case Double number -> !Double.isFinite(number);
            case String text -> text.getBytes(StandardCharsets.UTF_8).length > 5000;
            case null, default -> true;
        };
    }

    private void ensureOpen() {
        if (this.closed) {
            throw new IllegalStateException("DDUI session has closed");
        }
    }

    private void checkThread() {
        if (!this.player.getServer().isPrimaryThread()) {
            throw new IllegalStateException("DDUI sessions must be accessed on the server thread");
        }
    }

    private static final class Entry {

        private final DialogCodec.Variable variable;
        private Object value;
        private long count;

        private Entry(DialogCodec.Variable variable, Object value) {
            this.variable = variable;
            this.value = value;
        }
    }
}
