package org.cloudburstmc.server.level.tree;

@FunctionalInterface
public interface TreeDecorator {

    void place(TreePlacementContext context);
}
