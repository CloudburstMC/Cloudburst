package org.cloudburstmc.server.item;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.data.BookPage;
import org.cloudburstmc.api.item.data.WrittenBook;

import java.util.ArrayList;
import java.util.List;

/**
 * Bounds client-visible book content without changing the stored item.
 */
@UtilityClass
public class BookNetworkProjection {

    public static final int MAX_PAGES = 50;
    public static final int MAX_PAGE_LENGTH = 256;
    public static final int MAX_PHOTO_NAME_LENGTH = 256;
    private static final int MAX_METADATA_LENGTH = 256;

    public static ItemStack project(ItemStack item) {
        if (item.getType() != ItemTypes.WRITABLE_BOOK && item.getType() != ItemTypes.WRITTEN_BOOK) {
            return item;
        }

        WrittenBook book = item.get(ItemDataComponents.BOOK_DATA);
        if (book == null || isComplete(book)) {
            return item;
        }

        List<BookPage> pages = new ArrayList<>(Math.min(book.getPages().size(), MAX_PAGES));
        for (BookPage page : book.getPages().subList(0, Math.min(book.getPages().size(), MAX_PAGES))) {
            pages.add(new BookPage(bound(page.text(), MAX_PAGE_LENGTH), bound(page.photoName(), MAX_PHOTO_NAME_LENGTH)));
        }

        WrittenBook projected = WrittenBook.of(book.getGeneration(), bound(book.getTitle(), MAX_METADATA_LENGTH),
                bound(book.getAuthor(), MAX_METADATA_LENGTH), bound(book.getXuid(), MAX_METADATA_LENGTH),
                book.getId(), book.isResolved(), pages
        );

        return item.toBuilder().setData(ItemDataComponents.BOOK_DATA, projected).build();
    }

    public static boolean isComplete(WrittenBook book) {
        if (book.getPages().size() > MAX_PAGES || book.getTitle().length() > MAX_METADATA_LENGTH
                || book.getAuthor().length() > MAX_METADATA_LENGTH || book.getXuid().length() > MAX_METADATA_LENGTH) {
            return false;
        }

        return book.getPages().stream().allMatch(page -> page.text().length() <= MAX_PAGE_LENGTH && page.photoName().length() <= MAX_PHOTO_NAME_LENGTH);
    }

    private static String bound(String text, int limit) {
        if (text.length() <= limit) {
            return text;
        }

        int end = Character.isHighSurrogate(text.charAt(limit - 1)) ? limit - 1 : limit;
        return text.substring(0, end);
    }
}
