package com.example.omz.client;

import com.example.omz.entity.OmzFighterEntity;
import com.example.omz.registry.ModEntities;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "omz", bus = Mod.EventBusSubscriber.Bus.MOD, value = {Dist.CLIENT})
public class ClientModEvents {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.OMZ.get(), ctx -> make("omz", ctx));
        event.registerEntityRenderer(ModEntities.CHRISTAL.get(), ctx -> make("christal", ctx));
        event.registerEntityRenderer(ModEntities.ROXY.get(), ctx -> make("roxy", ctx));
        event.registerEntityRenderer(ModEntities.LILY.get(), ctx -> make("lily", ctx));
    }

    /** Cria o renderer do lutador e o guarda em {@link MorphClient#RENDERERS} para o morph reutilizar. */
    private static <T extends OmzFighterEntity> OmzFighterRenderer<T> make(String id, EntityRendererProvider.Context ctx) {
        OmzFighterRenderer<T> renderer = new OmzFighterRenderer<>(ctx,
                new ResourceLocation("omz", "textures/entity/" + id + ".png"),
                new ResourceLocation("omz", "models/entity/" + id + ".omzmodel"));
        MorphClient.RENDERERS.put(id, renderer);
        return renderer;
    }

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener)
                rm -> OmzFighterRenderer.invalidate());
    }
}
