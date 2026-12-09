package org.cloudburstmc.server.item.serializer;

import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.data.BookPage;
import org.cloudburstmc.api.item.data.WrittenBook;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.item.data.serializer.WrittenBookSerializer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WrittenBookSerializerTest {

    @Test
    void signaturesAndResolutionStateSurviveSerialization() {
        WrittenBookSerializer serializer = new WrittenBookSerializer();
        WrittenBook original = WrittenBook.of(1, "Title", "Author", "123456", 42, true,
                List.of(new BookPage("Page", "")));
        NbtMapBuilder tag = NbtMap.builder();

        serializer.serialize(ItemStack.from(ItemTypes.WRITTEN_BOOK), tag, original);
        WrittenBook restored = serializer.deserialize(ItemTypes.WRITTEN_BOOK.getId(), tag.build());

        assertNotNull(restored);
        assertEquals(original.getXuid(), restored.getXuid());
        assertEquals(original.getId(), restored.getId());
        assertTrue(restored.isResolved());
    }

    @Test
    void readsBedrockDraftPagesWithoutSignatureFields() {
        WrittenBookSerializer serializer = new WrittenBookSerializer();
        NbtMap tag = NbtMap.builder().putList("pages", NbtType.COMPOUND, List.of(
                NbtMap.builder().putString("text", "First page").build(),
                NbtMap.builder().putString("page", "Previously saved page").build())).build();

        WrittenBook book = serializer.deserialize(ItemTypes.WRITABLE_BOOK.getId(), tag);

        assertNotNull(book);
        assertEquals("", book.getTitle());
        assertEquals("First page", book.getPages().getFirst().text());
        assertEquals("Previously saved page", book.getPages().getLast().text());

        NbtMapBuilder serialized = NbtMap.builder();
        serializer.serialize(ItemStack.from(ItemTypes.WRITABLE_BOOK), serialized, book);
        NbtMap draft = serialized.build();
        NbtMap page = draft.getList("pages", NbtType.COMPOUND).getLast();

        assertEquals("Previously saved page", page.getString("text"));
        assertFalse(page.containsKey("page"));
        assertFalse(draft.containsKey("title"));
        assertFalse(draft.containsKey("generation"));
    }
}
