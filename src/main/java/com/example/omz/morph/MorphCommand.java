package com.example.omz.morph;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.example.omz.OmzMod;

import java.util.Collection;
import java.util.List;

/**
 * /omzmorph &lt;omz|crystal|roxy|lily&gt; [jogadores]   - transforma
 * /omzmorph clear [jogadores]                          - volta ao normal
 * /omzmorph get [jogador]                              - mostra o morph atual
 */
@Mod.EventBusSubscriber(modid = OmzMod.MODID)
public final class MorphCommand {
    private MorphCommand() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("omzmorph")
                .requires(src -> src.hasPermission(2));

        for (String id : MorphManager.IDS) {
            root.then(Commands.literal(MorphManager.commandName(id))
                    .executes(ctx -> set(ctx.getSource(), List.of(ctx.getSource().getPlayerOrException()), id))
                    .then(Commands.argument("targets", EntityArgument.players())
                            .executes(ctx -> set(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"), id))));
        }

        root.then(Commands.literal("clear")
                .executes(ctx -> set(ctx.getSource(), List.of(ctx.getSource().getPlayerOrException()), null))
                .then(Commands.argument("targets", EntityArgument.players())
                        .executes(ctx -> set(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"), null))));

        root.then(Commands.literal("get")
                .executes(ctx -> get(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(ctx -> get(ctx.getSource(), EntityArgument.getPlayer(ctx, "target")))));

        event.getDispatcher().register(root);
    }

    private static int set(CommandSourceStack source, Collection<ServerPlayer> players, String id) {
        for (ServerPlayer player : players) {
            MorphManager.set(player, id);
        }
        String what = id == null ? "voltou ao normal" : "virou " + MorphManager.displayName(id);
        Component msg = players.size() == 1
                ? Component.literal(players.iterator().next().getName().getString() + " " + what)
                : Component.literal(players.size() + " jogadores: " + what);
        source.sendSuccess(() -> msg, true);
        return players.size();
    }

    private static int get(CommandSourceStack source, ServerPlayer player) {
        String id = MorphManager.get(player);
        String name = player.getName().getString();
        source.sendSuccess(() -> Component.literal(id == null
                ? name + " nao esta transformado"
                : name + " esta transformado em " + MorphManager.displayName(id)), false);
        return id == null ? 0 : 1;
    }
}
