package com.smp.dragonreign.victor;

import java.util.Locale;

/**
 * Who gets the Dragonlord title and aura ({@code victor.mode} in config.yml).
 *
 * <p>The two holder modes make the title follow the egg: it is never stored, it is worked
 * out from who has the egg right now, so there is nothing to revoke when the egg moves.
 * {@link #EARNED} is the original behaviour, a permanent title for a week of unbroken
 * ownership.
 */
public enum VictorMode {

    /** Only the owner, online, with the egg on their person. Placing it drops the title. */
    HOLDING,
    /** The current owner while online, whether the egg is carried or placed. */
    KEEPER,
    /** Permanent title after {@code victor.threshold-hours} of unbroken ownership. */
    EARNED;

    public boolean followsEgg() {
        return this != EARNED;
    }

    public VictorMode next() {
        VictorMode[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public static VictorMode parse(String raw) {
        if (raw != null) {
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // fall through to the default
            }
        }
        return HOLDING;
    }
}
