package com.example.omz.morph;

import com.example.omz.OmzMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Eventos comuns (servidor e cliente) do sistema de morph. */
@Mod.EventBusSubscriber(modid = OmzMod.MODID)
public final class MorphEvents {
    private MorphEvents() {
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.refreshDimensions();
            MorphManager.syncTo(player, player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.refreshDimensions();
            MorphManager.syncTo(player, player);
        }
    }

    /** Garante que o morph passa para o jogador novo depois de morrer. */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        MorphManager.copyTag(event.getOriginal(), event.getEntity());
    }

    /** Quem passa a ver um jogador fica sabendo se ele esta transformado (sempre envia, mesmo vazio). */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof Player target && event.getEntity() instanceof ServerPlayer receiver) {
            MorphManager.syncTo(receiver, target);
        }
    }

    /** Hitbox do lutador enquanto transformado (roda no servidor e no cliente). */
    @SubscribeEvent
    public static void onSize(EntityEvent.Size event) {
        if (!MorphManager.RESIZE_HITBOX || !(event.getEntity() instanceof Player player)
                || MorphManager.get(player) == null) {
            return;
        }
        Pose pose = event.getPose();
        if (pose == Pose.STANDING) {
            event.setNewSize(EntityDimensions.scalable(MorphManager.STAND_WIDTH, MorphManager.STAND_HEIGHT));
            event.setNewEyeHeight(MorphManager.STAND_EYE);
        } else if (pose == Pose.CROUCHING) {
            event.setNewSize(EntityDimensions.scalable(MorphManager.STAND_WIDTH, MorphManager.CROUCH_HEIGHT));
            event.setNewEyeHeight(MorphManager.CROUCH_EYE);
        }
    }
}
