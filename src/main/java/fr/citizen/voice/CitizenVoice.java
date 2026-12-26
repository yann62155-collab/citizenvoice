package fr.citizen.voice;

import com.mojang.logging.LogUtils;
import fr.citizen.voice.net.VoiceNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Citizen Voix : chat vocal de proximité du serveur Citizen.
 * Audio natif dans Minecraft pour les clients Java équipés du mod. Les clients Bedrock ne disposent pas d'un client vocal compatible.
 */
@Mod(CitizenVoice.MODID)
public final class CitizenVoice {
    public static final String MODID = "citizenvoice";
    private static final Logger LOG = LogUtils.getLogger();

    private static VoiceConfig config;
    private static VoiceHub hub;

    /** Joueurs en ligne, lisibles depuis les threads audio. */
    private static final Map<UUID, ServerPlayer> ONLINE = new ConcurrentHashMap<>();
    private static Method bedrockCheck;
    private static Method adminCheck;
    private static int tick;

    public CitizenVoice(IEventBus modBus, ModContainer container) {
        VoiceLog.setSink((lvl, msg) -> {
            switch (lvl) {
                case "WARN" -> LOG.warn(msg);
                case "ERROR" -> LOG.error(msg);
                default -> LOG.info(msg);
            }
        });
        config = new VoiceConfig(FMLPaths.CONFIGDIR.get().resolve("citizenvoice").resolve("citizenvoice.properties"));
        hub = new VoiceHub(config);
        modBus.addListener(VoiceNetwork::register);
        NeoForge.EVENT_BUS.addListener(CitizenVoice::onServerStarted);
        NeoForge.EVENT_BUS.addListener(CitizenVoice::onServerStopping);
        NeoForge.EVENT_BUS.addListener(CitizenVoice::onTick);
        NeoForge.EVENT_BUS.addListener(CitizenVoice::onLogin);
        NeoForge.EVENT_BUS.addListener(CitizenVoice::onLogout);
        NeoForge.EVENT_BUS.addListener(CitizenVoice::onRespawn);
        NeoForge.EVENT_BUS.addListener(CitizenVoice::onCommands);
        if (ModList.get().isLoaded("citizenadmin")) {
            try {
                adminCheck = Class.forName("fr.citizen.admin.AdminService").getMethod("canUseTools", ServerPlayer.class);
            } catch (Throwable t) {
                LOG.warn("Citizen Admin présent mais API introuvable : {}", t.toString());
            }
        }
        if (ModList.get().isLoaded("citizenbedrock")) {
            try {
                bedrockCheck = Class.forName("fr.citizen.bedrock.BedrockPlayers").getMethod("isBedrock", UUID.class);
            } catch (Throwable t) {
                LOG.warn("Citizen Bedrock présent mais API introuvable : {}", t.toString());
            }
        } else {
            LOG.warn("Citizen Bedrock absent : détection Bedrock indisponible.");
        }
    }

    public static VoiceHub hub() {
        return hub;
    }

    /** Noms RP (Citizen Personnage / Citizen Noms), relus toutes les secondes. */
    private static final Map<UUID, String> RP_NAMES = new ConcurrentHashMap<>();

    /**
     * Nom RP du joueur : celui donné par Citizen Personnage ou Citizen Noms (nom affiché du joueur),
     * sans préfixe d'équipe ni couleurs. Pseudo Minecraft seulement si le joueur n'a pas de nom RP.
     */
    public static String rpName(ServerPlayer p) {
        String n = RP_NAMES.get(p.getUUID());
        return n != null ? n : computeRpName(p);
    }

    private static String computeRpName(ServerPlayer p) {
        String hrp = p.getGameProfile().getName();
        try {
            Component c = net.neoforged.neoforge.event.EventHooks.getPlayerDisplayName(p, Component.literal(hrp));
            String s = net.minecraft.ChatFormatting.stripFormatting(c.getString());
            if (s != null && !s.isBlank()) {
                return s.trim();
            }
        } catch (Throwable ignored) {
        }
        return hrp;
    }

    public static ServerPlayer onlinePlayer(UUID uuid) {
        return ONLINE.get(uuid);
    }

    // ------------------------------------------------------------------ cycle de vie

    private static void onServerStarted(ServerStartedEvent e) {
        config.load();
        LOG.info("CitizenVoice natif Java actif. Aucun serveur web vocal n'est démarré.");
    }

    static boolean reload() {
        config.load();
        hub.disconnectAll();
        return true;
    }

    private static void onServerStopping(ServerStoppingEvent e) {
        hub.disconnectAll();
        ONLINE.clear();
        Players.clear();
    }

    // ------------------------------------------------------------------ joueurs

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            ONLINE.put(p.getUUID(), p);
        }
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            ONLINE.put(p.getUUID(), p); // nouvel objet joueur après une mort
        }
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        UUID u = e.getEntity().getUUID();
        endPrivate(u, "déconnexion");
        ONLINE.remove(u);
        Players.remove(u);
        RP_NAMES.remove(u);
        hub.unregisterPc(u);
    }

    private static void onTick(ServerTickEvent.Post e) {
        MinecraftServer srv = e.getServer();
        Set<UUID> seen = new HashSet<>();
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
            seen.add(p.getUUID());
            ONLINE.put(p.getUUID(), p);
            if (tick % 20 == 0 || !RP_NAMES.containsKey(p.getUUID())) {
                RP_NAMES.put(p.getUUID(), computeRpName(p));
            }
            Players.put(new Players.Snap(p.getUUID(), rpName(p),
                    p.level().dimension().location().toString(), p.getX(), p.getEyeY(), p.getZ(),
                    p.getYHeadRot(), p.isSpectator()));
        }
        Players.all().removeIf(s -> !seen.contains(s.uuid()));
        ONLINE.keySet().removeIf(u -> !seen.contains(u));
        RP_NAMES.keySet().removeIf(u -> !seen.contains(u));

        if (tick % 40 == 0) {
            try {
                tickPrivate();
            } catch (Throwable t) {
                LOG.error("Appel privé", t);
            }
        }
        tick++;
    }

    /**
     * Joueur Bedrock (Xbox, PlayStation, Switch, téléphone, tablette) détecté par Citizen Bedrock.
     * Cette détection sert uniquement à afficher le message de compatibilité Bedrock.
     */
    static boolean isConsole(UUID uuid) {
        if (bedrockCheck != null) {
            try {
                return (Boolean) bedrockCheck.invoke(null, uuid);
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ information client

    /**
     * Admin autorisé à parler en privé : admin Citizen Admin en service (/cadmin ON), ou vrai OP.
     * Sans Citizen Admin sur le serveur : OP niveau 2.
     */
    static boolean isAdmin(ServerPlayer p) {
        if (adminCheck != null) {
            try {
                return (Boolean) adminCheck.invoke(null, p);
            } catch (Throwable ignored) {
                return false;
            }
        }
        return p.hasPermissions(2);
    }

    /**
     * Voix privée : l'admin parle au joueur visé, que lui seul entend, à n'importe quelle distance.
     * Le joueur n'est jamais prévenu (surprise RP) : aucun message, aucun nom affiché. Il continue de parler
     * normalement aux joueurs autour de lui, et l'admin l'entend partout pendant l'appel.
     */
    static void startPrivate(ServerPlayer admin, ServerPlayer target) {
        String tn = rpName(target);
        endPrivate(admin.getUUID(), null);
        endPrivate(target.getUUID(), null);
        hub.startPrivate(admin.getUUID(), rpName(admin), target.getUUID(), tn);
        admin.sendSystemMessage(Component.literal("§d§l🔒 Voix privée vers " + tn + "§r§d : lui seul t'entend, à n'importe "
                + "quelle distance, sans savoir qui lui parle. Il parle normalement aux joueurs autour de lui, "
                + "et toi tu l'entends partout. Fin : §f/voix prive stop"));
        if (!hub.canHear(target.getUUID())) {
            admin.sendSystemMessage(Component.literal("§7(" + tn + " n'a pas le chat vocal actif : il t'entendra dès qu'il l'aura.)"));
        }
    }

    /** Termine l'appel privé de ce joueur. Seul l'admin est prévenu : le joueur visé ne sait rien. */
    static void endPrivate(UUID u, String reason) {
        boolean uIsAdmin = hub.isPrivateAdmin(u);
        UUID other = hub.stopPrivate(u);
        if (other == null) {
            return;
        }
        ServerPlayer admin = ONLINE.get(uIsAdmin ? u : other);
        if (admin != null) {
            admin.sendSystemMessage(Component.literal("§d🔒 Voix privée terminée" + (reason != null ? " (" + reason + ")" : "") + "."));
            admin.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(Component.empty()));
        }
    }

    /** Toutes les 2 s : rappel à l'écran de l'admin, et fin automatique s'il quitte son service. */
    private static void tickPrivate() {
        for (ServerPlayer p : ONLINE.values()) {
            UUID other = hub.privatePartner(p.getUUID());
            if (other == null || !hub.isPrivateAdmin(p.getUUID())) {
                continue;
            }
            ServerPlayer o = ONLINE.get(other);
            if (o == null) {
                endPrivate(p.getUUID(), "le joueur s'est déconnecté");
                continue;
            }
            if (!isAdmin(p)) {
                endPrivate(p.getUUID(), "tu n'es plus en service");
                continue;
            }
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(Component.literal(
                    "§d🔒 Voix privée vers §f" + rpName(o) + " §d— lui seul t'entend")));
        }
    }

    /** Message pour un joueur Java PC qui tape /voix. */
    static void sendPcInfo(ServerPlayer p) {
        p.sendSystemMessage(Component.literal("§6§l⚜ Chat vocal de proximité ⚜"));
        if (hub.hasPcMod(p.getUUID())) {
            p.sendSystemMessage(Component.literal("§fLe chat vocal est actif : les joueurs à moins de §e"
                    + Math.round(hub.distance()) + " blocs§f t'entendent (§e" + Math.round(config.distanceChuchotement)
                    + " blocs§f en chuchotant). Touche §eV§f pour les réglages (micro, sortie son, volumes)."));
        } else {
            p.sendSystemMessage(Component.literal("§fIl te manque le mod §eCitizen Voix§f dans ton jeu. "
                    + "Mets à jour tes mods Citizen puis relance le jeu."));
        }
    }

    private static void onCommands(RegisterCommandsEvent e) {
        VoiceCommand.register(e.getDispatcher());
    }
}
