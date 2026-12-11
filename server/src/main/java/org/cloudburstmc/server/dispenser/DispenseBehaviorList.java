package org.cloudburstmc.server.dispenser;

import org.cloudburstmc.api.component.ComponentType;

import java.util.List;

/**
 * The behaviors a dispenser tries in order for an item.
 *
 * @param behaviors the behaviors in the order they are tried
 */
public record DispenseBehaviorList(List<DispenseBehavior> behaviors) {

    /**
     * Binds the dispense behaviors of an item type.
     */
    public static final ComponentType<DispenseBehaviorList> COMPONENT = ComponentType.of("cloudburst:dispense_behavior", DispenseBehaviorList.class);

    public DispenseBehaviorList {
        behaviors = List.copyOf(behaviors);
    }

    public static DispenseBehaviorList of(DispenseBehavior... behaviors) {
        return new DispenseBehaviorList(List.of(behaviors));
    }
}
