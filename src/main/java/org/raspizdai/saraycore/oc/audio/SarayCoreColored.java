package org.raspizdai.saraycore.oc.audio;

/**
 * Implemented (via mixin) by OC audio block entities that SarayCore makes
 * dye-paintable: tape drive, audio cable, speaker.
 *
 * <p><b>Deliberately not</b> {@code li.cil.oc.api.internal.Colored}. OC's
 * {@code EventHandlerHelper} registers a {@code ColoredCapability} for every
 * BE type whose instance matches {@code instanceof internal.Colored}. That
 * capability feeds into OC's cable color-connectivity check in
 * {@code Network.getConnectionColor} / {@code Cable.getConnectionColor}.
 * Adding it to the tape drive made colored cables refuse to connect to the
 * drive, so the {@code tape_drive} component vanished from the network.
 * Using our own interface keeps OC's capability system completely unaware.</p>
 *
 * <p>Colors are {@code 0xRRGGBB}. The default ({@link #DEFAULT_COLOR}) means
 * "unpainted" — it renders without tint and always connects. White dye resets
 * to the default.</p>
 */
public interface SarayCoreColored {
    /** Unpainted sentinel. Renders untinted; connects to any color. */
    int DEFAULT_COLOR = 0xCCCCCC;

    int getColor();

    void setColor(int color);
}
