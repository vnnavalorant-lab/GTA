package com.example.omz.morph;

import com.example.omz.entity.OmzFighterEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Estado do morph. No servidor o morph fica no NBT persistente do jogador (sobrevive a morte,
 * logout e reinicio); no cliente fica num cache preenchido por {@link MorphSyncPacket}.
 */
public final class MorphManager {
    /** Ids dos lutadores (iguais aos ids das entidades registradas). */
    public static final List<String> IDS = List.of("omz", "christal", "roxy", "lily");

    /** Chave dentro de {@link Player#PERSISTED_NBT_TAG}. */
    public static final String TAG = "OmzMorph";

    /** Se true, a hitbox do jogador vira a do lutador (0.9 x 2.55) enquanto estiver em morph. */
    public static final boolean RESIZE_HITBOX = true;
    public static final float STAND_WIDTH = OmzFighterEntity.WIDTH;
    public static final float STAND_HEIGHT = OmzFighterEntity.HEIGHT;
    public static final float STAND_EYE = 2.3f;
    public static final float CROUCH_HEIGHT = 2.1f;
    public static final float CROUCH_EYE = 1.9f;

    private static final Map<UUID, String> CLIENT = new ConcurrentHashMap<>();

    private MorphManager() {
    }

    /** Id do lutador em que o jogador esta transformado, ou null. Funciona nos dois lados. */
    @Nullable
    public static String get(Player player) {
        String id = player.level().isClientSide ? CLIENT.get(player.getUUID()) : readTag(player);
        return id != null && IDS.contains(id) ? id : null;
    }

    /** Nome usado no comando; o id interno "christal" continua para nao quebrar mundos salvos. */
    public static String commandName(String id) {
        return "christal".equals(id) ? "crystal" : id;
    }

    public static String displayName(String id) {
        String name = commandName(id);
        return name.substring(0, 1).toUpperCase() + name.substring(1);
    }

    // ------------------------------------------------------------------
    // Servidor
    // ------------------------------------------------------------------

    /** Define (ou, com null, remove) o morph e avisa quem esta vendo o jogador. */
    public static void set(ServerPlayer player, @Nullable String id) {
        writeTag(player, id);
        player.refreshDimensions();
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), packet(player));
    }

    /** Envia o morph de {@code target} para um unico jogador. */
    public static void syncTo(ServerPlayer receiver, Player target) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> receiver), packet(target));
    }

    /** Copia o morph de um jogador antigo para o novo (respawn/clone). */
    public static void copyTag(Player from, Player to) {
        String id = readTag(from);
        writeTag(to, id.isEmpty() ? null : id);
    }

    private static MorphSyncPacket packet(Player player) {
        String id = get(player);
        return new MorphSyncPacket(player.getUUID(), id == null ? "" : id);
    }

    private static String readTag(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getString(TAG);
    }

    private static void writeTag(Player player, @Nullable String id) {
        CompoundTag data = player.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        if (id == null) {
            persisted.remove(TAG);
        } else {
            persisted.putString(TAG, id);
        }
        data.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    // ------------------------------------------------------------------
    // Cliente (so dados; nenhuma classe de cliente aqui)
    // ------------------------------------------------------------------

    static void setClient(UUID uuid, String id) {
        if (id.isEmpty()) {
            CLIENT.remove(uuid);
        } else {
            CLIENT.put(uuid, id);
        }
    }

    public static void clearClient() {
        CLIENT.clear();
    }
}
