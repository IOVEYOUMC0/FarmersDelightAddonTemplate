package com.example.fdaddon;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExampleRecipeDiscoveryTest {
    @Test
    void theDiscoveryIdsReferToTheStewInTheExampleBook() {
        var book = new ExampleRecipeType();
        assertEquals("fdaddon:example", book.id());
        assertEquals("example_stew", book.recipes().getFirst().id());
        assertEquals(ExampleRecipeType.TYPE_ID, book.id());
        assertEquals(ExampleRecipeType.STEW_ID, book.recipes().getFirst().id());
    }
}
