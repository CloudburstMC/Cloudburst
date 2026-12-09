package org.cloudburstmc.server.item;

import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.data.BookPage;
import org.cloudburstmc.api.item.data.WrittenBook;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.BookEditPacket;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BookEditorTest {

    private TestPlayer connection;

    @BeforeEach
    void join() {
        this.connection = TestPlayer.join("BookEditor", HeadlessServer.level(), Vector3f.from(8.5f, 80, 8.5f));
    }

    @AfterEach
    void leave() {
        if (this.connection != null) {
            this.connection.leave();
        }
    }

    @ParameterizedTest
    @EnumSource(BookEditPacket.Action.class)
    void editsCannotOverwritePagesMissingFromTheClientProjection(BookEditPacket.Action action) {
        CloudPlayer player = this.connection.getPlayer();
        ItemStack original = book(Collections.nCopies(75, new BookPage("Original", "")));
        player.getInventory().setSelectedItem(original);

        assertFalse(BookEditor.edit(player, edit(player, action)));

        assertEquals(original, player.getInventory().getSelectedItem());
    }

    @Test
    void editingATruncatedPageCannotDiscardItsHiddenText() {
        CloudPlayer player = this.connection.getPlayer();
        ItemStack original = book(List.of(new BookPage("p".repeat(500), "")));
        player.getInventory().setSelectedItem(original);

        assertFalse(BookEditor.edit(player, edit(player, BookEditPacket.Action.REPLACE_PAGE)));

        assertEquals(original, player.getInventory().getSelectedItem());
    }

    @Test
    void ordinaryPagesRemainEditable() {
        CloudPlayer player = this.connection.getPlayer();
        player.getInventory().setSelectedItem(book(List.of(new BookPage("Original", ""))));

        assertTrue(BookEditor.edit(player, edit(player, BookEditPacket.Action.REPLACE_PAGE)));

        WrittenBook edited = player.getInventory().getSelectedItem().get(ItemDataComponents.BOOK_DATA);
        assertNotNull(edited);
        assertEquals(List.of(new BookPage("Replacement", "")), edited.getPages());
    }

    @Test
    void incomingEditsCannotIntroduceOversizedPhotoNames() {
        CloudPlayer player = this.connection.getPlayer();
        ItemStack original = book(List.of(new BookPage("Original", "")));
        player.getInventory().setSelectedItem(original);
        BookEditPacket packet = edit(player, BookEditPacket.Action.REPLACE_PAGE);
        packet.setPhotoName("p".repeat(257));

        assertFalse(BookEditor.edit(player, packet));

        assertEquals(original, player.getInventory().getSelectedItem());
    }

    private static BookEditPacket edit(CloudPlayer player, BookEditPacket.Action action) {
        BookEditPacket packet = new BookEditPacket();
        packet.setInventorySlot(player.getSelectedHotbarSlot());
        packet.setAction(action);
        packet.setPageNumber(0);
        packet.setSecondaryPageNumber(1);
        packet.setText("Replacement");
        packet.setPhotoName("");
        packet.setTitle("Title");
        packet.setAuthor("Author");
        return packet;
    }

    private static ItemStack book(List<BookPage> pages) {
        return ItemStack.builder(ItemTypes.WRITABLE_BOOK)
                .setData(ItemDataComponents.BOOK_DATA, WrittenBook.of(0, "", "", "", 0, false, pages)).build();
    }
}
