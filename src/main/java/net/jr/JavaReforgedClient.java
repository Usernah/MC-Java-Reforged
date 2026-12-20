package net.jr;

import net.minecraft.client.Minecraft;
import net.jr.client.input.InputApi;
import net.jr.client.input.binding.ModKeyBindings;
import net.jr.client.meta.MetaManager;
import net.jr.client.render.pipeline.ModRenderPipelines;
import net.jr.client.runtime.render.BuiltInGuiRenderObjects;
import net.jr.client.runtime.render.pass.WorldQuadRenderPass;
import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.client.ui.container.ContainerOriginClient;
import net.jr.client.skin.SkinRegistryStore;
import net.jr.network.ContainerOriginNetwork;
import net.jr.api.client.render.font.FontRegister;
import net.jr.api.client.render.glyph.GlyphProviders;
import net.jr.client.render.glyph.ControllerGlyphProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.jr.registry.ModFonts;
import net.jr.registry.ModUi;
import net.jr.registry.ModVideos;
import net.jr.api.client.video.VideoRegister;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterFeatureRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;

@Mod(value = Java_reforged.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public class JavaReforgedClient {
    public JavaReforgedClient(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        BuiltInGuiRenderObjects.register();
        ModFonts.bootstrap();
        ModUi.bootstrap();
        ModVideos.bootstrap();
        GlyphProviders.register(
            Identifier.fromNamespaceAndPath(Java_reforged.MODID, "controls"),
            ControllerGlyphProvider::new
        );
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        Java_reforged.LOGGER.info("HELLO FROM CLIENT SETUP");
        Java_reforged.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
        event.enqueueWork(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            ModKeyBindings.repairLegacyQuickMoveBinding(minecraft);
            InputApi.initializeGamepads();
        });
    }

    @SubscribeEvent
    static void onRegisterPacks(AddPackFindersEvent event) {
        event.addPackFinders(
            Identifier.fromNamespaceAndPath(Java_reforged.MODID, "resourcepacks/classic_music"),
            PackType.CLIENT_RESOURCES,
            Component.translatable("resourcePack.java_reforged.classic_music.name"),
            PackSource.BUILT_IN,
            false,
            Pack.Position.TOP
        );
    }

    @SubscribeEvent
    static void onRegisterReloadListeners(AddClientReloadListenersEvent event) {
        MetaManager.registerClientReloadListener(event);
        VideoRegister.registerClientReloadListener(event);
        FontRegister.registerClientReloadListener(event);
        UiDocumentManager.registerClientReloadListener(event);
        GlyphProviders.registerClientReloadListener(event);
        SkinRegistryStore.registerClientReloadListener(event);
    }

    @SubscribeEvent
    static void onRegisterRenderPipelines(RegisterRenderPipelinesEvent event) {
        ModRenderPipelines.register(event);
    }

    @SubscribeEvent
    static void onRegisterFeatureRenderers(RegisterFeatureRenderersEvent event) {
        WorldQuadRenderPass.registerSurfaceRenderer(event);
    }

    @SubscribeEvent
    static void onRegisterClientPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(ContainerOriginNetwork.OpenOrigin.TYPE, ContainerOriginClient::handle);
    }

}
