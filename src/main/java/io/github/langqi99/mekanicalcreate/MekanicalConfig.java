package io.github.langqi99.mekanicalcreate;

import net.minecraftforge.common.ForgeConfigSpec;

/** Common config for the shaft generation. */
public final class MekanicalConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    private static final ForgeConfigSpec.BooleanValue ENABLE_SHAFT_GENERATION = BUILDER
            .comment("Generate Forge Energy inside Mekanical machines from Create rotation.",
                    "When disabled, shafts transmit rotation without adding generator load.")
            .define("enableStressRequirement", true);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private MekanicalConfig() {
    }

    public static boolean shaftGenerationEnabled() {
        try {
            return ENABLE_SHAFT_GENERATION.get();
        } catch (IllegalStateException notLoadedYet) {
            return true;
        }
    }
}
