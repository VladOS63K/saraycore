package org.raspizdai.saraycore.oc.component;

import li.cil.oc.api.driver.DeviceInfo.DeviceAttribute;
import li.cil.oc.api.driver.DeviceInfo.DeviceClass;
import li.cil.oc.server.component.InternetCard;
import java.util.HashMap;
import java.util.Map;

/**
 * Tier&nbsp;4 Internet Card component — same behaviour as OC's
 * {@link InternetCard} but with 3× the read buffer (download speed).
 *
 * <p>The speed multiplier is applied by {@code MixinInternetCardRead} which
 * intercepts {@code TCPSocket.read} and {@code HTTPRequest.read} and triples
 * the {@code maxReadBuffer} cap when the owning card is an instance of this
 * class.</p>
 *
 * <p>This class is intentionally minimal: it only carries the marker that the
 * mixin checks, and overrides {@link #getDeviceInfo()} to give the card a
 * distinct product name so it shows up differently in tooltips.</p>
 */
public class InternetCardTier4 extends InternetCard {

    /** Marker field checked by {@code MixinInternetCardRead}. */
    public final boolean saraycoreTier4 = true;

    @Override
    public Map<String, String> getDeviceInfo() {
        // Reuse the parent's device info but override the product name.
        Map<String, String> info = new HashMap<>(super.getDeviceInfo());
        info.put(DeviceAttribute.Product, "SuperLink X-D4NK Ultra");
        return info;
    }
}
