package com.betterpvp.gametest;

import net.neoforged.bus.api.IEventBus;

/**
 * Automated checks of the server-side rules (run with {@code gradlew runGameTestServer}, or
 * {@code /test runall} in game). Each test is a plain function; positions are relative to the
 * test's spot in the GameTest world. The tests live in one class per subject; the shared
 * registration and helpers are in {@link GameTestSupport}.
 */
public final class BetterPvPGameTests {
    public static void register(IEventBus modBus) {
        CoreGameTests.register();
        SwapGameTests.register();
        DaggerGameTests.register();
        ScytheGloveGameTests.register();
        SpecialWeaponGameTests.register();
        AltarGameTests.register();
        GadgetGameTests.register();
        SamuraiGameTests.register();
        TrimGameTests.register();
        TrimComboGameTests.register();
        TrimComboGameTests.registerV132();
        TrimComboGameTests.registerV132More();
        TrimComboGameTests.registerPlayerCombos();
        TrimComboV133GameTests.register();
        GameTestSupport.FUNCTIONS.register(modBus);
        modBus.addListener(GameTestSupport::registerTests);
    }

    private BetterPvPGameTests() {}
}
