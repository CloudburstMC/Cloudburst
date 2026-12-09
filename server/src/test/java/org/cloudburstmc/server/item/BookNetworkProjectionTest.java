package org.cloudburstmc.server.item;

import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.data.BookPage;
import org.cloudburstmc.api.item.data.WrittenBook;
import org.cloudburstmc.nbt.NBTOutputStream;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.nbt.NbtUtils;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BookNetworkProjectionTest {

    @BeforeAll
    static void initialize() {
        BlockTestRegistry.get();
    }

    @Test
    void ordinaryBooksDoNotNeedAProjection() {
        ItemStack item = book(List.of(new BookPage("First page", "")));

        assertSame(item, BookNetworkProjection.project(item));
    }

    @Test
    void nonBookItemsAreUnchanged() {
        ItemStack item = ItemStack.from(ItemTypes.STONE);

        assertSame(item, BookNetworkProjection.project(item));
    }

    @Test
    void outgoingPageCountIsBoundedWithoutTruncatingTheStoredBook() {
        ItemStack item = book(Collections.nCopies(75, new BookPage("Page", "")));

        NbtMap network = networkTag(item);
        NbtMap stored = ItemStackNbtCodec.getSerializedTag(item);

        assertEquals(50, network.getList("pages", NbtType.COMPOUND).size());
        assertEquals(75, stored.getList("pages", NbtType.COMPOUND).size());
        assertEquals(75, item.getOrDefault(ItemDataComponents.BOOK_DATA, emptyBook()).getPages().size());
    }

    @Test
    void outgoingPagesDoNotSplitASurrogatePair() {
        String text = "a".repeat(255) + "\uD83D\uDE00";
        ItemStack item = book(List.of(new BookPage(text, "")));

        String projected = networkTag(item).getList("pages", NbtType.COMPOUND).getFirst().getString("text");

        assertEquals("a".repeat(255), projected);
        assertEquals(text, ItemStackNbtCodec.getSerializedTag(item).getList("pages", NbtType.COMPOUND)
                .getFirst().getString("text"));
    }

    @Test
    void bookMetadataIsBoundedOnlyOnTheNetwork() {
        String metadata = "m".repeat(1000);
        WrittenBook book = WrittenBook.of(0, metadata, metadata, metadata, 42, true,
                List.of(new BookPage("Page", metadata)));
        ItemStack item = ItemStack.builder(ItemTypes.WRITTEN_BOOK).setData(ItemDataComponents.BOOK_DATA, book).build();

        NbtMap network = networkTag(item);

        assertEquals("m".repeat(256), network.getString("title"));
        assertEquals("m".repeat(256), network.getString("author"));
        assertEquals("m".repeat(256), network.getString("xuid"));
        assertEquals("m".repeat(256), network.getList("pages", NbtType.COMPOUND).getFirst().getString("photoname"));
        assertSame(book, item.get(ItemDataComponents.BOOK_DATA));
    }

    @Test
    void maximumMultibyteBookContentFitsTheItemNbtBudget() throws IOException {
        String text = "\u0800".repeat(1000);
        WrittenBook book = WrittenBook.of(0, text, text, text, 42, true,
                Collections.nCopies(100, new BookPage(text, text)));
        ItemStack item = ItemStack.builder(ItemTypes.WRITTEN_BOOK).setData(ItemDataComponents.BOOK_DATA, book).build();

        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            try (NBTOutputStream output = NbtUtils.createWriterLE(bytes)) {
                output.writeTag(networkTag(item));
            }

            assertTrue(bytes.size() < 100 * 1024);
        }
    }

    @Test
    void aProjectedBookDoesNotLoseItsRemainingContentsWhenSavedAndReloaded() {
        List<BookPage> pages = Collections.nCopies(75, new BookPage("p".repeat(500), ""));
        ItemStack item = book(pages);
        networkTag(item);

        ItemStack restored = ItemStackNbtCodec.deserializeItem(ItemStackNbtCodec.serializeItem(item));

        assertEquals(pages, restored.getOrDefault(ItemDataComponents.BOOK_DATA, emptyBook()).getPages());
    }

    private static NbtMap networkTag(ItemStack item) {
        NbtMap tag = ItemStackPacketCodec.toNetwork(item).getTag();
        assertNotNull(tag);
        return tag;
    }

    private static ItemStack book(List<BookPage> pages) {
        WrittenBook book = WrittenBook.of(0, "", "", "", 0, false, pages);
        return ItemStack.builder(ItemTypes.WRITABLE_BOOK).setData(ItemDataComponents.BOOK_DATA, book).build();
    }

    private static WrittenBook emptyBook() {
        return WrittenBook.of(0, "", "", "", 0, false, List.of());
    }
}
