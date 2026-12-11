package org.cloudburstmc.server.inject;

import com.google.inject.AbstractModule;
import com.google.inject.Injector;
import jakarta.inject.Inject;
import org.cloudburstmc.api.Server;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;

class ServerInjectionTest {

    @Test
    void publicServerBindingUsesTheRunningInstance() {
        CloudServer server = HeadlessServer.get();
        assertSame(server, server.getInjector().getInstance(Server.class));
    }

    @Test
    void childInjectorsCanInjectThePublicServerInterface() {
        CloudServer server = HeadlessServer.get();
        Injector child = server.getInjector().createChildInjector(new AbstractModule() {
            @Override
            protected void configure() {
                this.bind(InjectedPlugin.class);
            }
        });

        assertSame(server, child.getInstance(InjectedPlugin.class).server);
    }

    private static final class InjectedPlugin {
        private final Server server;

        @Inject
        private InjectedPlugin(Server server) {
            this.server = server;
        }
    }
}
