package warstuff.worldgen;

/** Horizontal distances in blocks, measured from the right front wheel. */
public final class ConvoyRoute {
    private ConvoyRoute() {}

    public static int signal(int dx, int dz) {
        if (dx < -12 || dx > 12 || dz < -12 || dz > 12) return 0;
        int d = dx * dx + dz * dz;
        return d == 0 ? 4 : d <= 4 ? 3 : d <= 36 ? 2 : d <= 144 ? 1 : 0;
    }

    public static boolean inSector(int dx, int dz, int rightX, int rightZ) {
        if (dx < -24 || dx > 24 || dz < -24 || dz > 24
                || Math.abs((long) rightX) + Math.abs((long) rightZ) != 1) return false;
        int dot = dx * rightX + dz * rightZ;
        int cross = dx * rightZ - dz * rightX;
        int d = dx * dx + dz * dz;
        return d >= 144 && d <= 576 && dot > 0 && 3 * cross * cross <= dot * dot;
    }

    public static int serial(long seed, int x, int z) {
        return new java.util.Random(seed ^ x * 341873128712L ^ z * 132897987541L).nextInt(1000);
    }
}
