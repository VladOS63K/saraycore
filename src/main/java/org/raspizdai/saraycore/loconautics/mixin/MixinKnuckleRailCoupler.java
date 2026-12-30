package org.raspizdai.saraycore.loconautics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.raspizdai.saraycore.Config;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tames Create: Loconautics' knuckle coupler.
 *
 * <p>The mod resolves a coupled pair on rails as a hard distance constraint
 * between the two hinge points ({@code KnuckleRailCoupler}) and turns the gap
 * error into a speed change on both cars, up to {@code KnuckleTuning.MAX_DS}
 * (40 blocks/s) per physics step. On a curve at speed the linearised hinge
 * geometry does not match the real arc, so the constraint asks for a large
 * correction every step: the couple starts braking the train (the "shoved
 * backwards" feel) and oscillating.</p>
 *
 * <p>Two caps, both tunable in {@code saraycore-common.toml}:</p>
 * <ul>
 *   <li><b>knuckleMaxBiasSpeed</b> — the gap-correction speed. The stock code
 *       raises this to 6 blocks/s once the gap error passes
 *       {@code DEEP_ERROR_START}, which is meant for pulling a wedged or
 *       derailed car free but also fires on a fast curve. Capping it keeps the
 *       correction gentle and lets it converge over several steps instead.</li>
 *   <li><b>knuckleMaxDsPerStep</b> — how much speed one car can gain or lose
 *       from the coupler in one physics step. 2 blocks/s still lets the pair
 *       close a 0.3 block error in a few steps, but stops the solver from
 *       slamming a train to a halt in a single step.</li>
 * </ul>
 *
 * <p>Both caps only ever <em>reduce</em> the correction the stock solver asks
 * for: the constraint is still solved the same way, just never violently. The
 * mixin config is {@code required: false}, so a pack without Loconautics simply
 * skips it.</p>
 */
@Mixin(targets = "com.lycoris.loconautics.content.knuckle.KnuckleRailCoupler", remap = false)
public class MixinKnuckleRailCoupler {
    /** Used when the config has not been read yet (or a session lacks it). */
    private static final double DEFAULT_MAX_BIAS = 1.0;
    private static final double DEFAULT_MAX_DS = 2.0;

    /**
     * Caps the gap-correction speed returned by {@code biasLimit(double)}.
     * Stock: 1 block/s up to a 0.3 block error, then a ramp to 6 blocks/s.
     */
    @Inject(method = "biasLimit", at = @At("RETURN"), cancellable = true)
    private static void saraycore$capBias(double error, CallbackInfoReturnable<Double> cir) {
        double cap = maxBias();
        double value = cir.getReturnValueD();
        if (Math.abs(value) > cap) {
            cir.setReturnValue(Math.copySign(cap, value));
        }
    }

    /**
     * Caps the speed change applied to a body in {@code apply(Body, double)}.
     * The second {@code Math.max} in that method is the "clip ds to +-limit"
     * step; the first belongs to the train-vs-train contact push, which is left
     * alone so collisions still separate.
     */
    @ModifyExpressionValue(method = "apply",
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(DD)D", ordinal = 1))
    private static double saraycore$capAppliedSpeed(double original) {
        double cap = maxDs();
        return Math.max(-cap, Math.min(cap, original));
    }

    private static double maxBias() {
        try {
            return Config.KNUCKLE_MAX_BIAS_SPEED.getAsDouble();
        } catch (Throwable ignored) {
            return DEFAULT_MAX_BIAS;
        }
    }

    private static double maxDs() {
        try {
            return Config.KNUCKLE_MAX_DS_PER_STEP.getAsDouble();
        } catch (Throwable ignored) {
            return DEFAULT_MAX_DS;
        }
    }
}
