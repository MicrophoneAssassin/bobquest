package dev.mcrpg.test;

import dev.mcrpg.McRpg;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(McRpg.MODID)
@PrefixGameTestTemplate(false)
public class SmokeTests {
    @GameTest(template = "empty")
    public static void modIsLoaded(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded(McRpg.MODID), "mcrpg is not loaded");
        helper.succeed();
    }
}
