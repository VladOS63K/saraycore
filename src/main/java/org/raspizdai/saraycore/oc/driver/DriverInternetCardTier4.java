package org.raspizdai.saraycore.oc.driver;

import li.cil.oc.api.network.EnvironmentHost;
import li.cil.oc.api.network.ManagedEnvironment;
import li.cil.oc.api.prefab.DriverItem;
import li.cil.oc.api.driver.item.Slot;
import net.minecraft.world.item.ItemStack;
import org.raspizdai.saraycore.oc.component.InternetCardTier4;
import org.raspizdai.saraycore.oc.init.SarayCoreOCItems;

/**
 * Driver for SarayCore's Tier&nbsp;4 Internet Card.
 *
 * <p>Recognises the {@code saraycore:internet_card_t4} item, reports it as a
 * {@link Slot#Card} of {@link Tier#Four}, and creates an
 * {@link InternetCardTier4} environment — identical to OC's internet card but
 * with 3× read speed (see {@code MixinInternetCardRead}).</p>
 */
public class DriverInternetCardTier4 extends DriverItem {

    public DriverInternetCardTier4() {
        super(SarayCoreOCItems.INTERNET_CARD_T4.get().getDefaultInstance());
    }

    @Override
    public String slot(ItemStack stack) {
        return Slot.Card;
    }

    @Override
    public int tier(ItemStack stack) {
        // Tier.Four == 3 (Scala final val is inlined and not accessible from Java)
        return 3;
    }

    @Override
    public ManagedEnvironment createEnvironment(ItemStack stack, EnvironmentHost host) {
        if (host.getEnvironmentLevel() != null && host.getEnvironmentLevel().isClientSide) {
            return null;
        }
        return new InternetCardTier4();
    }
}
