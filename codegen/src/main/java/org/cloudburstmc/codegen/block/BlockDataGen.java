package org.cloudburstmc.codegen.block;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.codegen.support.DataGenSupport;
import org.cloudburstmc.codegen.support.IdentifierCatalogGenerator;

import java.io.IOException;

@UtilityClass
public class BlockDataGen {

    public static void generate() throws IOException {
        IdentifierCatalogGenerator.generate(DataGenSupport.SERVER_SOURCES,
                "org.cloudburstmc.server.block", "BlockDefinitionComponentType", "BlockDefinitionComponents",
                "Built-in block definition component identifiers. A listed identifier does not imply server support.",
                DataGenSupport.loadIdentifiers("block/block_definition_components.json", "components")
        );
    }
}
