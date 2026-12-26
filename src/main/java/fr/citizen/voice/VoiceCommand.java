package fr.citizen.voice;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * Commandes du chat vocal natif Java.
 * Aucun code navigateur, QR code, URL ou serveur web n'est utilisé.
 */
final class VoiceCommand {
    private VoiceCommand() {
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("voix")
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (CitizenVoice.isConsole(p.getUUID())) {
                        p.sendSystemMessage(Component.literal("§6§l⚜ CitizenVoice ⚜"));
                        p.sendSystemMessage(Component.literal("§eLe vocal natif Bedrock n'est pas encore disponible."));
                        p.sendSystemMessage(Component.literal("§7Aucun site, QR code ou navigateur ne sera demandé."));
                        p.sendSystemMessage(Component.literal("§7Le vocal reste disponible directement en jeu pour les clients Java équipés de CitizenVoice."));
                    } else {
                        CitizenVoice.sendPcInfo(p);
                    }
                    return 1;
                })
                .then(Commands.literal("statut").requires(s -> s.hasPermission(2)).executes(c -> {
                    VoiceHub hub = CitizenVoice.hub();
                    List<String> connected = new java.util.ArrayList<>();
                    for (ServerPlayer p : c.getSource().getServer().getPlayerList().getPlayers()) {
                        if (hub.hasPcMod(p.getUUID())) {
                            String rp = CitizenVoice.rpName(p);
                            String hrp = p.getGameProfile().getName();
                            connected.add(rp.equals(hrp) ? rp : rp + " §7(" + hrp + ")§e");
                        }
                    }
                    connected.sort(String.CASE_INSENSITIVE_ORDER);
                    c.getSource().sendSuccess(() -> Component.literal("§6[Voix] §fMode : §eclient natif Java uniquement"
                            + " §f| Distance : §e" + Math.round(hub.distance()) + " blocs"
                            + " §f| Chuchotement : §e" + Math.round(hub.config().distanceChuchotement) + " blocs"
                            + " §f| Joueurs Java connectés : §e" + hub.pcCount()), false);
                    c.getSource().sendSuccess(() -> Component.literal("§6[Voix] §f" + connected.size()
                            + " joueur(s) actif(s)" + (connected.isEmpty() ? "." : " : §e" + String.join("§f, §e", connected))), false);
                    c.getSource().sendSuccess(() -> Component.literal("§7Les joueurs Bedrock n'ont pas encore de client audio natif compatible."), false);
                    return connected.size();
                }))
                .then(Commands.literal("prive")
                        .then(Commands.literal("stop").executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            // le joueur visé ne doit pas savoir qu'il est en appel privé : seul l'admin peut l'arrêter
                            if (CitizenVoice.hub().privatePartner(p.getUUID()) == null || !CitizenVoice.hub().isPrivateAdmin(p.getUUID())) {
                                c.getSource().sendFailure(Component.literal("[Voix] Tu n'es pas en appel privé."));
                                return 0;
                            }
                            CitizenVoice.endPrivate(p.getUUID(), null);
                            return 1;
                        }))
                        .then(Commands.argument("joueur", EntityArgument.player()).executes(c -> {
                            ServerPlayer admin = c.getSource().getPlayerOrException();
                            if (!CitizenVoice.isAdmin(admin)) {
                                c.getSource().sendFailure(Component.literal("[Voix] Réservé aux administrateurs en service (/cadmin)."));
                                return 0;
                            }
                            ServerPlayer target = EntityArgument.getPlayer(c, "joueur");
                            if (target == admin) {
                                c.getSource().sendFailure(Component.literal("[Voix] Choisis un autre joueur."));
                                return 0;
                            }
                            if (CitizenVoice.isConsole(admin.getUUID()) || CitizenVoice.isConsole(target.getUUID())) {
                                c.getSource().sendFailure(Component.literal("[Voix] L'appel privé vocal est actuellement réservé aux clients Java."));
                                return 0;
                            }
                            CitizenVoice.startPrivate(admin, target);
                            return 1;
                        })))
                .then(Commands.literal("recharger").requires(s -> s.hasPermission(2)).executes(c -> {
                    CitizenVoice.reload();
                    c.getSource().sendSuccess(() -> Component.literal("§6[Voix] §aConfiguration rechargée. Aucun serveur web vocal n'est lancé."), true);
                    return 1;
                })));
    }
}
