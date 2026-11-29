package fr.citizen.voice;

import java.nio.charset.StandardCharsets;

/**
 * Générateur de QR code sans dépendance (mode octets, correction d'erreur niveau L, versions 1 à 6,
 * jusqu'à 134 caractères). D'après l'algorithme de référence de la norme ISO/IEC 18004.
 */
public final class QrCode {
    private static final int[] ECC_PER_BLOCK = {-1, 7, 10, 15, 20, 26, 18};
    private static final int[] NUM_BLOCKS = {-1, 1, 1, 1, 1, 1, 2};

    public final int size;
    private final boolean[][] modules;
    private final boolean[][] isFunction;

    private QrCode(int version) {
        size = version * 4 + 17;
        modules = new boolean[size][size];
        isFunction = new boolean[size][size];
    }

    /** true = module noir. x = colonne, y = ligne. */
    public boolean get(int x, int y) {
        return x >= 0 && y >= 0 && x < size && y < size && modules[y][x];
    }

    public static QrCode encode(String text) {
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        for (int ver = 1; ver <= 6; ver++) {
            int capacityBits = dataCodewords(ver) * 8;
            int needed = 4 + 8 + data.length * 8;
            if (needed <= capacityBits) {
                return build(ver, data);
            }
        }
        throw new IllegalArgumentException("Texte trop long pour le QR code : " + text.length());
    }

    private static QrCode build(int ver, byte[] data) {
        int capBits = dataCodewords(ver) * 8;
        BitBuf bb = new BitBuf();
        bb.append(0b0100, 4);
        bb.append(data.length, 8);
        for (byte b : data) {
            bb.append(b & 0xFF, 8);
        }
        bb.append(0, Math.min(4, capBits - bb.len));
        bb.append(0, (8 - bb.len % 8) % 8);
        for (int pad = 0xEC; bb.len < capBits; pad ^= 0xEC ^ 0x11) {
            bb.append(pad, 8);
        }
        byte[] dataCw = new byte[bb.len / 8];
        for (int i = 0; i < bb.len; i++) {
            if (bb.bits[i]) {
                dataCw[i >>> 3] |= (byte) (1 << (7 - (i & 7)));
            }
        }
        QrCode qr = new QrCode(ver);
        qr.drawFunctionPatterns(ver);
        qr.drawCodewords(qr.addEcc(ver, dataCw));
        int best = 0;
        long bestScore = Long.MAX_VALUE;
        for (int m = 0; m < 8; m++) {
            qr.applyMask(m);
            qr.drawFormatBits(m);
            long s = qr.penalty();
            if (s < bestScore) {
                best = m;
                bestScore = s;
            }
            qr.applyMask(m); // annule (XOR)
        }
        qr.applyMask(best);
        qr.drawFormatBits(best);
        return qr;
    }

    // ------------------------------------------------------------------ motifs fixes

    private void setF(int x, int y, boolean dark) {
        modules[y][x] = dark;
        isFunction[y][x] = true;
    }

    private void drawFunctionPatterns(int ver) {
        for (int i = 0; i < size; i++) {
            setF(6, i, i % 2 == 0);
            setF(i, 6, i % 2 == 0);
        }
        finder(3, 3);
        finder(size - 4, 3);
        finder(3, size - 4);
        int[] pos = alignmentPositions(ver);
        int n = pos.length;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if ((i == 0 && j == 0) || (i == 0 && j == n - 1) || (i == n - 1 && j == 0)) {
                    continue;
                }
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dx = -2; dx <= 2; dx++) {
                        setF(pos[i] + dx, pos[j] + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
                    }
                }
            }
        }
        drawFormatBits(0); // réserve la place
    }

    private void finder(int x, int y) {
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                int d = Math.max(Math.abs(dx), Math.abs(dy));
                int xx = x + dx;
                int yy = y + dy;
                if (xx >= 0 && xx < size && yy >= 0 && yy < size) {
                    setF(xx, yy, d != 2 && d != 4);
                }
            }
        }
    }

    private static int[] alignmentPositions(int ver) {
        if (ver == 1) {
            return new int[0];
        }
        int num = ver / 7 + 2;
        int step = (ver * 8 + num * 3 + 5) / (num * 4 - 4) * 2;
        int[] r = new int[num];
        r[0] = 6;
        for (int i = num - 1, p = ver * 4 + 10; i >= 1; i--, p -= step) {
            r[i] = p;
        }
        return r;
    }

    private void drawFormatBits(int mask) {
        int data = 1 << 3 | mask; // niveau L = 01
        int rem = data;
        for (int i = 0; i < 10; i++) {
            rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
        }
        int bits = (data << 10 | rem) ^ 0x5412;
        for (int i = 0; i <= 5; i++) {
            setF(8, i, bit(bits, i));
        }
        setF(8, 7, bit(bits, 6));
        setF(8, 8, bit(bits, 7));
        setF(7, 8, bit(bits, 8));
        for (int i = 9; i < 15; i++) {
            setF(14 - i, 8, bit(bits, i));
        }
        for (int i = 0; i < 8; i++) {
            setF(size - 1 - i, 8, bit(bits, i));
        }
        for (int i = 8; i < 15; i++) {
            setF(8, size - 15 + i, bit(bits, i));
        }
        setF(8, size - 8, true);
    }

    // ------------------------------------------------------------------ données + correction d'erreur

    private static int rawDataModules(int ver) {
        int r = (16 * ver + 128) * ver + 64;
        if (ver >= 2) {
            int num = ver / 7 + 2;
            r -= (25 * num - 10) * num - 55;
            if (ver >= 7) {
                r -= 36;
            }
        }
        return r;
    }

    private static int dataCodewords(int ver) {
        return rawDataModules(ver) / 8 - ECC_PER_BLOCK[ver] * NUM_BLOCKS[ver];
    }

    private byte[] addEcc(int ver, byte[] data) {
        int numBlocks = NUM_BLOCKS[ver];
        int eccLen = ECC_PER_BLOCK[ver];
        int raw = rawDataModules(ver) / 8;
        int numShort = numBlocks - raw % numBlocks;
        int shortLen = raw / numBlocks;
        byte[][] blocks = new byte[numBlocks][];
        byte[] div = rsDivisor(eccLen);
        for (int i = 0, k = 0; i < numBlocks; i++) {
            int datLen = shortLen - eccLen + (i < numShort ? 0 : 1);
            byte[] dat = java.util.Arrays.copyOfRange(data, k, k + datLen);
            k += datLen;
            byte[] block = java.util.Arrays.copyOf(dat, shortLen + 1);
            byte[] ecc = rsRemainder(dat, div);
            System.arraycopy(ecc, 0, block, block.length - eccLen, eccLen);
            blocks[i] = block;
        }
        byte[] result = new byte[raw];
        for (int i = 0, k = 0; i < blocks[0].length; i++) {
            for (int j = 0; j < blocks.length; j++) {
                if (i != shortLen - eccLen || j >= numShort) {
                    result[k++] = blocks[j][i];
                }
            }
        }
        return result;
    }

    private static byte[] rsDivisor(int degree) {
        byte[] r = new byte[degree];
        r[degree - 1] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = 0; j < r.length; j++) {
                r[j] = (byte) gfMul(r[j] & 0xFF, root);
                if (j + 1 < r.length) {
                    r[j] ^= r[j + 1];
                }
            }
            root = gfMul(root, 0x02);
        }
        return r;
    }

    private static byte[] rsRemainder(byte[] data, byte[] div) {
        byte[] r = new byte[div.length];
        for (byte b : data) {
            int factor = (b ^ r[0]) & 0xFF;
            System.arraycopy(r, 1, r, 0, r.length - 1);
            r[r.length - 1] = 0;
            for (int i = 0; i < r.length; i++) {
                r[i] ^= (byte) gfMul(div[i] & 0xFF, factor);
            }
        }
        return r;
    }

    private static int gfMul(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = (z << 1) ^ ((z >>> 7) * 0x11D);
            z ^= ((y >>> i) & 1) * x;
        }
        return z & 0xFF;
    }

    private void drawCodewords(byte[] data) {
        int i = 0;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) {
                right = 5;
            }
            for (int vert = 0; vert < size; vert++) {
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    boolean upward = ((right + 1) & 2) == 0;
                    int y = upward ? size - 1 - vert : vert;
                    if (!isFunction[y][x] && i < data.length * 8) {
                        modules[y][x] = bit(data[i >>> 3], 7 - (i & 7));
                        i++;
                    }
                }
            }
        }
    }

    private void applyMask(int mask) {
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                boolean inv = switch (mask) {
                    case 0 -> (x + y) % 2 == 0;
                    case 1 -> y % 2 == 0;
                    case 2 -> x % 3 == 0;
                    case 3 -> (x + y) % 3 == 0;
                    case 4 -> (x / 3 + y / 2) % 2 == 0;
                    case 5 -> x * y % 2 + x * y % 3 == 0;
                    case 6 -> (x * y % 2 + x * y % 3) % 2 == 0;
                    default -> ((x + y) % 2 + x * y % 3) % 2 == 0;
                };
                modules[y][x] ^= inv & !isFunction[y][x];
            }
        }
    }

    /** Pénalité simplifiée (suites de même couleur, blocs 2x2, équilibre noir/blanc). */
    private long penalty() {
        long r = 0;
        for (int pass = 0; pass < 2; pass++) {
            for (int a = 0; a < size; a++) {
                int run = 0;
                boolean prev = false;
                for (int b = 0; b < size; b++) {
                    boolean c = pass == 0 ? modules[a][b] : modules[b][a];
                    if (b > 0 && c == prev) {
                        run++;
                        if (run == 5) {
                            r += 3;
                        } else if (run > 5) {
                            r++;
                        }
                    } else {
                        run = 1;
                    }
                    prev = c;
                }
            }
        }
        int dark = 0;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (modules[y][x]) {
                    dark++;
                }
                if (x < size - 1 && y < size - 1) {
                    boolean c = modules[y][x];
                    if (c == modules[y][x + 1] && c == modules[y + 1][x] && c == modules[y + 1][x + 1]) {
                        r += 3;
                    }
                }
            }
        }
        int total = size * size;
        r += (long) (Math.abs(dark * 20 - total * 10) + total - 1) / total * 10;
        return r;
    }

    private static boolean bit(int x, int i) {
        return ((x >>> i) & 1) != 0;
    }

    private static final class BitBuf {
        boolean[] bits = new boolean[2048];
        int len;

        void append(int val, int n) {
            for (int i = n - 1; i >= 0; i--) {
                bits[len++] = ((val >>> i) & 1) != 0;
            }
        }
    }
}
