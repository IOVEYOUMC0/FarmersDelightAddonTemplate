package com.example.fdaddon;

import com.huidu.farmersdelight.api.util.DebugToolExtension;
import com.huidu.farmersdelight.api.util.DebugToolRegistry;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;
import java.util.function.Predicate;

/**
 * Runtime probe for the FarmersDelight surface this template compiles against.
 *
 * The template is copied by third parties and may be installed next to an older FarmersDelight build
 * that predates api.compat.ce. A direct reference to ContentRegistration in onLoad would
 * throw NoClassDefFoundError before any onEnable gate could run, so the probe uses reflection and
 * is the first thing both lifecycle callbacks execute.
 */
final class TemplateApiProbe {

    private TemplateApiProbe() {
    }

    static boolean supportsRequiredApi() {
        try {
            Class<?> apiType = Class.forName("com.huidu.farmersdelight.api.FarmersDelightApi");
            Object api = apiType.getMethod("get").invoke(null);
            if (api == null) {
                return false;
            }
            int revision = (Integer) apiType.getMethod("apiVersion").invoke(api);
            boolean compatCe = (Boolean) apiType.getMethod("hasFeature", String.class)
                    .invoke(api, "compat-ce");
            boolean deliveryReceipts = (Boolean) apiType.getMethod("hasFeature", String.class)
                    .invoke(api, "item-delivery-receipts");
            return supportsRequiredFeatures(revision, feature -> {
                if (feature.equals("compat-ce")) return compatCe;
                return feature.equals("item-delivery-receipts") && deliveryReceipts;
            });
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            // Older FD: apiVersion does not exist yet, or the class is absent entirely.
            return false;
        }
    }

    static boolean supportsRequiredFeatures(int revision, Predicate<String> hasFeature) {
        return revision >= 4 && hasFeature.test("compat-ce")
                && hasFeature.test("item-delivery-receipts");
    }

    static boolean tryGiveOrDrop(Player player, Location dropAt, ItemStack item) {
        try {
            Class<?> deliveryType = Class.forName("com.huidu.farmersdelight.api.util.ItemDelivery");
            Method delivery = deliveryType.getMethod("tryGiveOrDrop", Player.class, Location.class, ItemStack.class);
            return Boolean.TRUE.equals(delivery.invoke(null, player, dropAt, item));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            return false;
        }
    }

    static boolean registerDebugExtension(DebugToolExtension extension) {
        try {
            return Boolean.TRUE.equals(DebugToolRegistry.class
                    .getMethod("registerIfAbsent", DebugToolExtension.class).invoke(null, extension));
        } catch (ReflectiveOperationException | LinkageError failure) {
            return false;
        }
    }

    static void unregisterDebugExtension(DebugToolExtension extension) {
        if (extension == null) return;
        try {
            DebugToolRegistry.class.getMethod("unregister", String.class, DebugToolExtension.class)
                    .invoke(null, extension.name(), extension);
        } catch (ReflectiveOperationException | LinkageError failure) {
            // Registration uses the same optional API.
        }
    }
}
