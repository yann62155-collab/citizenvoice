package fr.citizen.voice;

/**
 * Image 128 x 128 d'une carte Minecraft : le QR code du chat vocal, et le code à 6 chiffres écrit en dessous.
 * Renvoie un tableau de booléens (true = noir), ligne par ligne.
 */
public final class QrMap {
    public static final int SIZE = 128;

    // police 3x5 : chaque caractère = 5 lignes de 3 bits
    private static final String CHARS = "0123456789CODE:";
    private static final int[][] GLYPHS = {
            {7, 5, 5, 5, 7}, {2, 6, 2, 2, 7}, {7, 1, 7, 4, 7}, {7, 1, 7, 1, 7}, {5, 5, 7, 1, 1},
            {7, 4, 7, 1, 7}, {7, 4, 7, 5, 7}, {7, 1, 2, 2, 2}, {7, 5, 7, 5, 7}, {7, 5, 7, 1, 7},
            {7, 4, 4, 4, 7}, {7, 5, 5, 5, 7}, {6, 5, 5, 5, 6}, {7, 4, 6, 4, 7}, {0, 2, 0, 2, 0}};

    private QrMap() {
    }

    public static boolean[] render(String url, String code) {
        boolean[] px = new boolean[SIZE * SIZE];
        QrCode qr = QrCode.encode(url);
        int quiet = 2;
        int textH = 16;
        int scale = Math.max(1, (SIZE - textH) / (qr.size + 2 * quiet));
        int w = qr.size * scale;
        int ox = (SIZE - w) / 2;
        int oy = Math.max(quiet * scale, (SIZE - textH - w) / 2);
        for (int y = 0; y < qr.size; y++) {
            for (int x = 0; x < qr.size; x++) {
                if (qr.get(x, y)) {
                    fill(px, ox + x * scale, oy + y * scale, scale, scale);
                }
            }
        }
        String text = "CODE " + code;
        int ts = 2; // taille des lettres
        int tw = text.length() * 4 * ts - ts;
        int ty = oy + w + Math.max(2, (SIZE - (oy + w) - 5 * ts) / 2);
        drawText(px, text, (SIZE - tw) / 2, Math.min(ty, SIZE - 5 * ts - 1), ts);
        return px;
    }

    private static void drawText(boolean[] px, String s, int x, int y, int scale) {
        for (char c : s.toCharArray()) {
            int idx = CHARS.indexOf(c);
            if (idx >= 0) {
                int[] g = GLYPHS[idx];
                for (int row = 0; row < 5; row++) {
                    for (int col = 0; col < 3; col++) {
                        if (((g[row] >> (2 - col)) & 1) != 0) {
                            fill(px, x + col * scale, y + row * scale, scale, scale);
                        }
                    }
                }
            }
            x += 4 * scale;
        }
    }

    private static void fill(boolean[] px, int x, int y, int w, int h) {
        for (int j = y; j < y + h; j++) {
            for (int i = x; i < x + w; i++) {
                if (i >= 0 && j >= 0 && i < SIZE && j < SIZE) {
                    px[j * SIZE + i] = true;
                }
            }
        }
    }
}
