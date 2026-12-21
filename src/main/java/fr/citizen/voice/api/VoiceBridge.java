package fr.citizen.voice.api;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Accès au micro des joueurs PC pour d'autres mods Citizen (pont vocal Discord de Citizen Discord).
 * Le récepteur reçoit pour chaque trame de 20 ms : { UUID du joueur, short[] PCM 16 kHz (320 échantillons), Boolean chuchote }.
 */
public final class VoiceBridge {
    private static volatile Consumer<Object[]> tap;

    private VoiceBridge() {
    }

    public static void setTap(Consumer<Object[]> receiver) {
        tap = receiver;
    }

    public static void publish(UUID speaker, short[] pcm16, boolean whisper) {
        Consumer<Object[]> t = tap;
        if (t == null) return;
        try {
            t.accept(new Object[]{speaker, pcm16, whisper});
        } catch (RuntimeException ignored) {
            // un récepteur en panne ne doit jamais couper la voix en jeu
        }
    }
}
