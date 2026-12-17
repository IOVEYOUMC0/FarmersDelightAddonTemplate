package com.example.fdaddon;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExampleContainerDeliveryReceiptTest {

    @Test
    void refusedHandbackRestoresTheStoredItem() throws IOException {
        String behavior = Files.readString(Path.of("src/main/java/com/example/fdaddon/ExampleContainerBehavior.java"));
        int receipt = behavior.indexOf("delivered = ItemDelivery.tryGiveOrDrop(player, null, taken[0])");
        int refused = behavior.indexOf("if (!delivered)", receipt);
        int restore = behavior.indexOf("controller.restore(taken[0])", refused);
        int stop = behavior.indexOf("return InteractionResult.SUCCESS_AND_CANCEL;", restore);
        int success = behavior.indexOf("fdaddon.example_container_taken");
        String controller = Files.readString(Path.of("src/main/java/com/example/fdaddon/ExampleContainerController.java"));
        assertTrue(receipt >= 0 && refused > receipt && restore > refused && stop > restore && success > stop);
        assertTrue(controller.contains("public boolean restore(ItemStack item)"));
        assertTrue(controller.contains("if (restored) markChanged();"));
        assertFalse(Files.readString(Path.of("src/main/java/com/example/fdaddon/TemplateApiProbe.java"))
                .contains("tryGiveOrDrop"), "the receipt should be linked at build time");
    }
}
