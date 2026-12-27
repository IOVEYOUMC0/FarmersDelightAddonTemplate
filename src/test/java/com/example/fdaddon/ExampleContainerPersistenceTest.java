package com.example.fdaddon;

import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class ExampleContainerPersistenceTest {
    @Test
    void malformedAndEmptyTagsStayOccupiedAcrossTwoLoads() {
        CompoundTag source = new CompoundTag();
        source.putString("slot_0", "future representation");
        source.put("slot_1", new CompoundTag());
        source.putInt("item_data_version", 4321);
        source.putInt("item_data_version_0", 1700);
        source.putInt("item_data_version_1", 1800);
        for (int attempt = 0; attempt < 2; attempt++) {
            ExampleContainerController controller = new ExampleContainerController(null);
            controller.loadContents(source, 4321, (tag, version) -> fail("invalid compound reached the codec"));
            assertFalse(controller.isEmpty());
            assertNull(controller.reserveOne());
            assertFalse(controller.store(new Stack(1)));
            CompoundTag saved = save(controller);
            assertEquals(source, saved);
            source = saved;
        }
    }

    @Test
    void aFailedEncodingCannotBeReportedAsAnEmptySlot() {
        ExampleContainerController controller = new ExampleContainerController(null);
        assertTrue(controller.store(new Stack(1)));
        assertThrows(IllegalStateException.class,
                () -> controller.saveContents(new CompoundTag(), 4321, stack -> null));
        assertThrows(IllegalStateException.class,
                () -> controller.saveContents(new CompoundTag(), 4321, stack -> new CompoundTag()));
        assertEquals(1, save(controller).getCompound("slot_0").getInt("amount"));
    }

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

    @Test
    void refusedDeliveryRestoresTheOriginalSlotAndCountBesideAnUnreadableItem() {
        for (int bad = 0; bad < 2; bad++) {
            for (int amount : new int[] {1, 4}) {
                String blocked = "slot_" + bad;
                String live = "slot_" + (1 - bad);
                CompoundTag source = new CompoundTag();
                CompoundTag unreadable = new CompoundTag();
                unreadable.putString("diagnostic", "future item");
                source.put(blocked, unreadable);
                source.put(live, encode(new Stack(amount)));
                source.putInt("item_data_version", 4321);
                source.putInt("item_data_version_" + bad, 1700);
                ExampleContainerController controller = load(source);

                ItemStack taken = controller.reserveOne();
                assertEquals(1, taken.getAmount());
                assertNull(controller.takeOne(), "a second interaction cannot take a reserved item");
                assertFalse(controller.restore(taken.clone()), "only the original receipt is valid");
                assertEquals(source, save(controller), "an in-flight save retains the source");
                assertTrue(controller.restore(taken));
                assertFalse(controller.restore(taken), "a second rejection cannot add another item");
                CompoundTag saved = save(controller);
                assertEquals(unreadable, saved.getCompound(blocked));
                assertEquals(1700, saved.getInt("item_data_version_" + bad));
                assertEquals(amount, saved.getCompound(live).getInt("amount"));

                ExampleContainerController reloaded = load(saved);
                ItemStack retry = reloaded.reserveOne();
                reloaded.confirm(retry);
                assertFalse(reloaded.restore(retry));
                ExampleContainerController remaining = load(save(reloaded));
                for (int i = 1; i < amount; i++) {
                    assertEquals(1, remaining.takeOne().getAmount());
                }
                assertNull(remaining.takeOne());
                assertEquals(unreadable, save(remaining).getCompound(blocked));
            }
        }
    }

    @Test
    void immediateWithdrawalCannotOverwriteAnInterveningStore() {
        ExampleContainerController controller = new ExampleContainerController(null);
        assertTrue(controller.store(new Stack(1)));
        ItemStack first = controller.takeOne();
        assertTrue(controller.restore(first));
        ItemStack second = controller.takeOne();
        assertTrue(controller.store(new Stack(1)));
        assertFalse(controller.restore(second));
        assertEquals(1, controller.takeOne().getAmount());
        assertNull(controller.takeOne());
    }

    private static ExampleContainerController load(CompoundTag source) {
        ExampleContainerController controller = new ExampleContainerController(null);
        controller.loadContents(source, 4321, (tag, version) ->
                version == 1700 ? null : new Stack(tag.getInt("amount")));
        return controller;
    }

    private static CompoundTag save(ExampleContainerController controller) {
        CompoundTag saved = new CompoundTag();
        controller.saveContents(saved, 4321, ExampleContainerPersistenceTest::encode);
        return saved;
    }

    private static CompoundTag encode(ItemStack stack) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("amount", stack.getAmount());
        return tag;
    }

    private static final class Stack extends ItemStack {
        private int amount;
        Stack(int amount) { this.amount = amount; }
        @Override public boolean isEmpty() { return amount <= 0; }
        @Override public int getAmount() { return amount; }
        @Override public void setAmount(int amount) { this.amount = amount; }
        @Override public ItemStack clone() { return new Stack(amount); }
    }
}
