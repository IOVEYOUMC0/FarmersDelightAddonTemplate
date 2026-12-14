package com.example.fdaddon;

import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExampleContainerPersistenceTest {
    @Test
    void anUnreadableTagAndItsOriginalVersionSurviveLoadAndSave() {
        ExampleContainerController controller = new ExampleContainerController(null);
        CompoundTag source = new CompoundTag();
        CompoundTag unreadable = new CompoundTag();
        unreadable.putString("diagnostic", "original payload");
        source.put("slot_1", unreadable);
        source.putInt("item_data_version", 1700);

        controller.loadContents(source, 4321, (tag, version) -> {
            assertEquals(1700, version);
            tag.putString("diagnostic", "decoder mutated input before failing");
            throw new IllegalArgumentException("unreadable item");
        });
        CompoundTag saved = new CompoundTag();
        controller.saveContents(saved, 4321);

        assertEquals(unreadable, saved.getCompound("slot_1"));
        assertEquals(1700, saved.getInt("item_data_version_1"));
    }
}
