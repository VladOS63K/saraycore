package org.raspizdai.saraycore.oc.driver;

import li.cil.oc.api.driver.item.Slot;
import li.cil.oc.api.network.EnvironmentHost;
import li.cil.oc.api.network.ManagedEnvironment;
import li.cil.oc.api.prefab.DriverItem;
import net.minecraft.world.item.ItemStack;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.oc.component.ExampleComponent;

/**
 * Example item driver that turns SarayCore's {@code example_item} into an
 * OpenComputers upgrade component.
 *
 * <p>This is the "add your own component" path: implement a
 * {@link li.cil.oc.api.driver.DriverItem}, pick a {@link Slot} type, and in
 * {@link #createEnvironment} return the {@link ManagedEnvironment} that holds
 * your {@link li.cil.oc.api.machine.Callback}s.</p>
 *
 * <p>To bind a different item, change what is passed to {@code super(...)}.
 * To support several items, pass multiple stacks.</p>
 */
public class ExampleComponentDriver extends DriverItem {
    public ExampleComponentDriver() {
        // Bind to SarayCore's example item. Items are registered by the time
        // this driver is instantiated (during common setup / init phase).
        super(SarayCore.EXAMPLE_ITEM.get().getDefaultInstance());
    }

    @Override
    public String slot(ItemStack stack) {
        return Slot.Upgrade;
    }

    @Override
    public ManagedEnvironment createEnvironment(ItemStack stack, EnvironmentHost host) {
        return new ExampleComponent();
    }
}
