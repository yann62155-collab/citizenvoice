package fr.citizen.voice;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Configuration du chat vocal natif Java :
 * config/citizenvoice/citizenvoice.properties.
 */
public final class VoiceConfig {
    /** Distance d'écoute en blocs. */
    public double distance = 20;
    /** Distance quand un joueur chuchote. */
    public double distanceChuchotement = 3;

    // Conservés pour lire proprement d'anciennes configurations pendant la transition.
    public int dureeCodeMinutes = 10;
    public int dureeSessionHeures = 24;

    private final Path file;

    public VoiceConfig(Path file) {
        this.file = file;
    }

    public Path dir() {
        return file.getParent();
    }

    public void load() {
        Properties p = new Properties();
        try {
            Files.createDirectories(file.getParent());
            if (Files.exists(file)) {
                try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    p.load(r);
                }
            }
        } catch (IOException e) {
            VoiceLog.error("Lecture de la config impossible", e);
        }
        distance = doubleOf(p, "distance", distance);
        distanceChuchotement = doubleOf(p, "distance_chuchotement", distanceChuchotement);
        if (distance <= 0) distance = 20;
        if (distanceChuchotement <= 0) distanceChuchotement = 3;
        save();
    }

    public void save() {
        String txt = """
                # CitizenVoice — chat vocal natif pour les clients Java équipés du mod.
                # Aucun serveur web, URL, QR code ou navigateur n'est utilisé.
                version_config=3
                # Distance d'écoute en blocs (voix normale)
                distance=%s
                # Distance d'écoute quand un joueur chuchote
                distance_chuchotement=%s
                """.formatted(distance, distanceChuchotement);
        try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write(txt);
        } catch (IOException e) {
            VoiceLog.error("Écriture de la config impossible", e);
        }
    }

    private static double doubleOf(Properties p, String k, double def) {
        try {
            return Double.parseDouble(p.getProperty(k, String.valueOf(def)).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
