package com.example.omz.client;

import com.example.omz.OmzMod;
import com.example.omz.morph.MorphManager;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Troca o render do jogador pelo do lutador quando ele esta transformado. */
@Mod.EventBusSubscriber(modid = OmzMod.MODID, value = Dist.CLIENT)
public final class MorphClientEvents {
    private MorphClientEvents() {
    }

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        String id = MorphManager.get(player);
        if (id == null || player.isSpectator()) {
            return;
        }
        OmzFighterRenderer<?> renderer = MorphClient.RENDERERS.get(id);
        if (renderer == null) {
            return;
        }
        event.setCanceled(true); // some o corpo vanilla (armadura e itens passam a ser desenhados pelo rig)
        if (player.isInvisible()) {
            return;
        }
        ((OmzFighterRenderer<Player>) renderer).render(player, player.getYRot(), event.getPartialTick(),
                event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight());
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            MorphClient.tick();
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        MorphClient.reset();
    }
}
