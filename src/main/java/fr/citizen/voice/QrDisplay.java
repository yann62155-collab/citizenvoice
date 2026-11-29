package fr.citizen.voice;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * QR code du chat vocal pour les joueurs console (Bedrock) uniquement.
 * Tant que le joueur n'est pas connecté au site, une carte avec le QR code (et le code à 6 chiffres)
 * apparaît dans sa main gauche, et le lien + le code restent affichés au-dessus de sa barre d'objets.
 * La carte est seulement affichée (fausse), jamais ajoutée à l'inventaire : rien ne peut être perdu,
 * jeté ou dupliqué. Elle disparaît dès que le joueur est connecté au chat vocal.
 */
final class QrDisplay {
    /** Numéro de carte réservé, loin des cartes réelles du monde. */
    private static final MapId MAP_ID = new MapId(1_900_000_000);
    private static final int OFFHAND_SLOT = 45;

    private static final class State {
        String code;
        boolean shown;
        long mapSentAt;
    }

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private QrDisplay() {
    }

    /** Appelé toutes les 2 secondes. */
    static void tick(MinecraftServer srv, VoiceHub hub, VoiceConfig cfg) {
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
            UUID u = p.getUUID();
            boolean want = cfg.qrConsole && CitizenVoice.isConsole(u) && !hub.isConnected(u);
            State st = STATES.get(u);
            if (!want) {
                if (st != null && st.shown) {
                    hide(p);
                }
                STATES.remove(u);
                continue;
            }
            if (st == null) {
                st = new State();
                STATES.put(u, st);
            }
            String code = hub.currentCode(u);
            if (code == null) {
                code = hub.createCode(u, p.getGameProfile().getName());
            }
            long now = System.currentTimeMillis();
            if (!code.equals(st.code) || now - st.mapSentAt > 30_000) {
                sendMap(p, cfg.publicUrl() + "/?code=" + code, code);
                st.code = code;
                st.mapSentAt = now;
            }
            // la carte n'est affichée que si la main gauche est vide (on ne cache jamais un vrai objet)
            if (p.getOffhandItem().isEmpty()) {
                ItemStack map = new ItemStack(Items.FILLED_MAP);
                map.set(DataComponents.MAP_ID, MAP_ID);
                map.set(DataComponents.CUSTOM_NAME, Component.literal("§6Chat vocal — scanne-moi"));
                p.connection.send(new ClientboundContainerSetSlotPacket(0, p.inventoryMenu.getStateId(), OFFHAND_SLOT, map));
                st.shown = true;
            } else if (st.shown) {
                hide(p);
                st.shown = false;
            }
            String shownUrl = cfg.publicUrl().replaceFirst("^https?://", "");
            p.connection.send(new ClientboundSetActionBarTextPacket(Component.literal(
                    "§6Chat vocal : §f" + shownUrl + " §6— code §e§l" + code)));
        }
    }

    private static void sendMap(ServerPlayer p, String url, String code) {
        boolean[] px = QrMap.render(url, code);
        byte white = MapColor.SNOW.getPackedId(MapColor.Brightness.HIGH);
        byte black = MapColor.COLOR_BLACK.getPackedId(MapColor.Brightness.NORMAL);
        byte[] colors = new byte[QrMap.SIZE * QrMap.SIZE];
        for (int i = 0; i < colors.length; i++) {
            colors[i] = px[i] ? black : white;
        }
        p.connection.send(new ClientboundMapItemDataPacket(MAP_ID, (byte) 0, true, Optional.empty(),
                Optional.of(new MapItemSavedData.MapPatch(0, 0, QrMap.SIZE, QrMap.SIZE, colors))));
    }

    /** Remet le vrai contenu de la main gauche et efface le texte. */
    private static void hide(ServerPlayer p) {
        p.connection.send(new ClientboundContainerSetSlotPacket(0, p.inventoryMenu.getStateId(), OFFHAND_SLOT,
                p.getOffhandItem().copy()));
        p.connection.send(new ClientboundSetActionBarTextPacket(Component.empty()));
    }

    static void forget(UUID u) {
        STATES.remove(u);
    }
}
