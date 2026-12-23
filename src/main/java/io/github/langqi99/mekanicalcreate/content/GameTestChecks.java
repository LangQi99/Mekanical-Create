package io.github.langqi99.mekanicalcreate.content;

import java.util.Objects;
import net.minecraft.gametest.framework.GameTestHelper;

public final class GameTestChecks {
    private GameTestChecks() {
    }

    public static void equal(GameTestHelper helper, Object actual, Object expected, String message) {
        helper.assertTrue(Objects.equals(actual, expected), message + " expected " + expected + ", got " + actual);
    }
}
