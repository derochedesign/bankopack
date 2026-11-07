package dev.bankopack.tweaks;

import com.mojang.logging.LogUtils;
import dev.bankopack.tweaks.debug.TerrainStatsCommand;
import dev.bankopack.tweaks.shaders.ShaderSwitcher;
import dev.bankopack.tweaks.world.CreatureProbabilityModifier;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(BankopackTweaks.MODID)
public class BankopackTweaks {
    public static final String MODID = "bankopack";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<MapCodec<? extends BiomeModifier>> BIOME_MODIFIERS =
        DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, MODID);

    static {
        BIOME_MODIFIERS.register("creature_probability", () -> CreatureProbabilityModifier.CODEC);
    }

    public BankopackTweaks(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, Config.SPEC);
        BIOME_MODIFIERS.register(modBus);
        modBus.addListener(dev.bankopack.tweaks.network.LeavingPayload::register);
        NeoForge.EVENT_BUS.addListener(TerrainStatsCommand::register);
        dev.bankopack.tweaks.world.JoinProtection.register();
        dev.bankopack.tweaks.world.KeepModFlagsOnDeath.register();
        if (ModList.get().isLoaded("mtr")) dev.bankopack.tweaks.world.MtrNodeDrops.register();
        if (ModList.get().isLoaded("rctmod")) dev.bankopack.tweaks.world.StoryTrainerAnnouncer.register();
        if (ModList.get().isLoaded("cobblemon")) dev.bankopack.tweaks.world.ShinyAnnouncer.register();
        if (ModList.get().isLoaded("cobblemon")) dev.bankopack.tweaks.world.LegendaryAnnouncer.register();
        if (ModList.get().isLoaded("cobblemon") && ModList.get().isLoaded("ftbchunks")) dev.bankopack.tweaks.world.ClaimedChunkPokemonBlocker.register();
        if (ModList.get().isLoaded("irons_spellbooks")) dev.bankopack.tweaks.world.AncientKnightNerf.register();
        if (ModList.get().isLoaded("spell_power") && ModList.get().isLoaded("rearm")) dev.bankopack.tweaks.world.MagicProtectionMerger.register();
        if (FMLEnvironment.dist == Dist.DEDICATED_SERVER) dev.bankopack.tweaks.world.ShutdownWatchdog.register();
        if (FMLEnvironment.dist == Dist.DEDICATED_SERVER) dev.bankopack.tweaks.world.VoteRestart.register();

        if (FMLEnvironment.dist == Dist.CLIENT) {
            BankopackClient.init(modBus, container);
            // ShaderSwitcher references Iris classes, so only touch it when Iris is present.
            // The JEI plugin is discovered by JEI itself via @JeiPlugin, so it needs no wiring here.
            if (ModList.get().isLoaded("iris")) {
                NeoForge.EVENT_BUS.addListener(ShaderSwitcher::onClientTick);
            } else {
                LOGGER.info("Iris not installed; dimension-based shader switching is inactive");
            }
            if (ModList.get().isLoaded("jei")) {
                NeoForge.EVENT_BUS.addListener(dev.bankopack.tweaks.jei.FtbRecipeKeys::onKeyPressed);
            }
        }
    }
}
