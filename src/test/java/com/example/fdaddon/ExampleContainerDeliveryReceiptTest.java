package com.example.fdaddon;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ExampleContainerDeliveryReceiptTest {

    @Test
    void refusedHandbackRestoresTheStoredItem() throws IOException {
        String behavior = Files.readString(Path.of("src/main/java/com/example/fdaddon/ExampleContainerBehavior.java"));
        int receipt = behavior.indexOf("TemplateApiProbe.tryGiveOrDrop(player, null, taken[0])");
        int restore = behavior.indexOf("controller.restore(taken[0])", receipt);
        String controller = Files.readString(Path.of("src/main/java/com/example/fdaddon/ExampleContainerController.java"));
        assertTrue(receipt >= 0 && restore > receipt);
        assertTrue(controller.contains("public boolean restore(ItemStack item)"));
        assertTrue(controller.contains("if (restored) markChanged();"));
        assertTrue(Files.readString(Path.of("src/main/java/com/example/fdaddon/TemplateApiProbe.java"))
                .contains("getMethod(\"tryGiveOrDrop\", Player.class, Location.class, ItemStack.class)"));
    }
}
