package org.cloudburstmc.api.form;

import java.util.Objects;

/**
 * A resource pack texture path or an image URL.
 *
 * @param type how the client locates the image
 * @param data the texture path or URL for the selected source type
 */
public record FormImage(Type type, String data) {

    public FormImage {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(data, "data");
    }

    /**
     * The source from which the client loads a form image.
     */
    public enum Type {
        /**
         * A texture path within the client's active resource packs.
         */
        PATH,
        /**
         * An image URL fetched by the client.
         */
        URL
    }
}
