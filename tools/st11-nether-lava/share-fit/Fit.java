// ST-11 share fit, offline (not part of the build). Replays the vanilla weighted draw of the st11_lava_sea set with the
// per-build acceptance roll (same formula as St11LavaStructure.acceptanceRoll) over the site probe's per-chunk hit dump
// (artifact st11-site-probe: hits-<seed>.bin). Compile and run against the Minecraft 26.3 jar only:
//   javac -cp <minecraft jar + libraries> Fit.java
//   java  -cp <same>:. Fit <dir with hits-*.bin> <ids in structure order> <weights> <acceptances> [eval|fit|search|greedy]
// The committed weights and acceptances (PR #394, PROVISIONAL) came from "greedy" starting at
// 10000,30,10000,10000,30000,10000,100,100 with acceptance 0.5 for H and I, A then fixed at its inverse-squared ratio to D.
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import java.nio.file.*;
import java.util.*;

/** Offline replay of the ST-11 weighted draw with acceptance over the site-probe hit dump. */
public class Fit {
    static final long[] SEEDS = {1101L, 10079L, 314159265L, 867530926L, 20261218L};
    static final int HALF = 64, SIDE = 128, N = 8;
    static String[] ids;
    static byte[][] bits; static double[][][] roll;

    static int pick(long seed, int cx, int cz, int[] w, byte b, double[] r, double[] acc) {
        List<Integer> options = new ArrayList<>(); int total = 0;
        for (int e = 0; e < N; e++) { options.add(e); total += w[e]; }
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(seed, cx, cz);
        while (!options.isEmpty()) {
            int choice = random.nextInt(total); int index = 0;
            for (int o : options) { choice -= w[o]; if (choice < 0) break; index++; }
            int sel = options.get(index);
            if ((b >> sel & 1) != 0 && (acc[sel] >= 1.0 || r[sel] < acc[sel])) return sel;
            options.remove(index); total -= w[sel];
        }
        return -1;
    }

    /** = St11LavaStructure.acceptanceRoll */
    static double roll(long seed, int cx, int cz, String id) {
        WorldgenRandom r = new WorldgenRandom(new LegacyRandomSource(0L));
        r.setLargeFeatureWithSalt(seed, cx, cz, 0x5711_0000 ^ id.hashCode());
        return r.nextDouble();
    }

    static double[] shares(int[] w, double[] acc) {
        long[] c = new long[N]; long sum = 0, all = 0;
        for (int k = 0; k < SEEDS.length; k++) for (int i = 0; i < SIDE * SIDE; i++) {
            all++;
            int got = pick(SEEDS[k], i % SIDE - HALF, i / SIDE - HALF, w, bits[k][i], roll[k][i], acc);
            if (got >= 0) { c[got]++; sum++; }
        }
        double[] s = new double[N + 1];
        for (int j = 0; j < N; j++) s[j] = c[j] / (double) sum;
        s[N] = sum / (double) all;
        return s;
    }

    public static void main(String[] a) throws Exception {
        Path dir = Path.of(a[0]);
        ids = a[1].split(",");
        bits = new byte[SEEDS.length][]; roll = new double[SEEDS.length][SIDE * SIDE][N];
        for (int k = 0; k < SEEDS.length; k++) {
            bits[k] = Files.readAllBytes(dir.resolve("hits-" + SEEDS[k] + ".bin"));
            for (int i = 0; i < SIDE * SIDE; i++) for (int s = 0; s < N; s++)
                roll[k][i][s] = roll(SEEDS[k], i % SIDE - HALF, i / SIDE - HALF, ids[s]);
        }
        int[] w = Arrays.stream(a[2].split(",")).mapToInt(Integer::parseInt).toArray();
        double[] acc = Arrays.stream(a[3].split(",")).mapToDouble(Double::parseDouble).toArray();
        String mode = a.length > 4 ? a[4] : "eval";
        int h = Arrays.asList(ids).indexOf("st11_barter_exchange"), iI = Arrays.asList(ids).indexOf("st11_scriptorium_abbey");
        if (mode.equals("greedy")) {
            int A = Arrays.asList(ids).indexOf("st11_chainhold");
            double[] wd = new double[N]; for (int s = 0; s < N; s++) wd[s] = w[s];
            double best = obj(shares(w, acc), acc, h, iI, A);
            for (int it = 0; it < 200; it++) {
                double bObj = best; double[] bW = null, bA = null;
                for (int s = 0; s < N; s++) {
                    if (s == h || s == iI || s == A) continue;
                    for (double m : new double[] {1.25, 0.8, 1.08, 0.926}) {
                        double[] t = wd.clone(); t[s] *= m;
                        int[] ti = new int[N]; for (int j = 0; j < N; j++) ti[j] = Math.max(1, (int) Math.round(t[j]));
                        double o = obj(shares(ti, acc), acc, h, iI, A);
                        if (o < bObj - 1e-9) { bObj = o; bW = t; bA = acc; }
                    }
                }
                int[] cur = new int[N]; for (int j = 0; j < N; j++) cur[j] = Math.max(1, (int) Math.round(wd[j]));
                for (int k : new int[] {h, iI}) for (double d : new double[] {0.05, -0.05}) {
                    double[] ac = acc.clone(); ac[k] = Math.round((ac[k] + d) * 20) / 20.0;
                    if (ac[k] < 0.5 || ac[k] > 1.0) continue;
                    double o = obj(shares(cur, ac), ac, h, iI, A);
                    if (o < bObj - 1e-9) { bObj = o; bW = wd; bA = ac; }
                }
                if (bW == null) break;
                wd = bW; acc = bA; best = bObj;
                for (int j = 0; j < N; j++) w[j] = Math.max(1, (int) Math.round(wd[j]));
                System.out.println("it " + it + " obj=" + String.format("%.5f", best) + " w=" + Arrays.toString(w) + " acc=" + Arrays.toString(acc) + " " + fmt(shares(w, acc)));
            }
            return;
        }
        if (mode.equals("search")) {
            int g = Arrays.asList(ids).indexOf("st11_penal_galley"), A = Arrays.asList(ids).indexOf("st11_chainhold");
            for (double f : new double[] {1, 1.25, 1.5, 2, 2.5, 3, 4}) for (int gw = 4; gw <= 24; gw += 2) {
                int[] t = w.clone();
                for (int s = 0; s < N; s++) if (s != g && s != h && s != iI && s != A) t[s] = (int) Math.round(w[s] * f);
                t[A] = (int) Math.round(w[A] * f);
                t[g] = gw;
                double best = 9; double[] ba = null; double[] bs = null;
                for (int x = 20; x >= 10; x--) for (int y = 20; y >= 10; y--) {
                    double[] ac = acc.clone(); ac[h] = x / 20.0; ac[iI] = y / 20.0;
                    double[] q = shares(t, ac);
                    double err = Math.abs(q[h] - 0.22) + Math.abs(q[iI] - 0.19);
                    if (err < best - 1e-9) { best = err; ba = ac; bs = q; }
                }
                boolean ok = Math.abs(bs[h] - 0.22) <= 0.01 && Math.abs(bs[iI] - 0.19) <= 0.01;
                boolean others = true;
                for (int s = 0; s < N; s++) if (s != A && s != h && s != iI && (bs[s] < 0.06 || bs[s] > 0.20)) others = false;
                System.out.println((ok && others ? "OK " : "-- ") + "f=" + f + " g=" + gw + " w=" + Arrays.toString(t) + " rH=" + ba[h] + " rI=" + ba[iI] + " " + fmt(bs));
            }
            return;
        }
        if (mode.equals("fit")) {
            double[] wd = new double[N]; for (int s = 0; s < N; s++) wd[s] = w[s];
            double[] sh = shares(w, acc);
            for (int round = 0; round < 10; round++) {
                double best = 9; double[] bestAcc = acc;
                for (int x = 20; x >= 10; x--) for (int y = 20; y >= 10; y--) {
                    double[] t = acc.clone(); t[h] = x / 20.0; t[iI] = y / 20.0;
                    double[] q = shares(w, t);
                    double err = Math.abs(q[h] - 0.22) + Math.abs(q[iI] - 0.19);
                    if (err < best - 1e-9) { best = err; bestAcc = t; }
                }
                acc = bestAcc; sh = shares(w, acc);
                for (int k = 0; k < 80; k++) {
                    boolean ch = false;
                    for (int s = 0; s < N; s++) {
                        if (s == h || s == iI || ids[s].equals("st11_chainhold")) continue;
                        if (sh[s] < 0.062) { wd[s] *= 1.08; ch = true; } else if (sh[s] > 0.198) { wd[s] /= 1.08; ch = true; }
                    }
                    if (!ch) break;
                    for (int s = 0; s < N; s++) w[s] = Math.max(1, (int) Math.round(wd[s]));
                    sh = shares(w, acc);
                }
                System.out.println("round " + round + " w=" + Arrays.toString(w) + " acc=" + Arrays.toString(acc) + " sh=" + fmt(sh));
                boolean ok = Math.abs(sh[h] - 0.22) <= 0.01 && Math.abs(sh[iI] - 0.19) <= 0.01;
                for (int s = 0; s < N; s++) if (!ids[s].equals("st11_chainhold") && (sh[s] < 0.06 || sh[s] > 0.20)) ok = false;
                if (ok) break;
            }
        } else {
            System.out.println("w=" + Arrays.toString(w) + " acc=" + Arrays.toString(acc) + " sh=" + fmt(shares(w, acc)));
        }
    }

    static double obj(double[] q, double[] acc, int h, int iI, int A) {
        double o = 10 * (Math.max(0, Math.abs(q[h] - 0.22) - 0.008) + Math.max(0, Math.abs(q[iI] - 0.19) - 0.008));
        for (int s = 0; s < N; s++) {
            if (s == h || s == iI || s == A) continue;
            o += 5 * (Math.max(0, 0.065 - q[s]) + Math.max(0, q[s] - 0.195));
        }
        o += 0.002 * (2 - acc[h] - acc[iI]);           // prefer the higher acceptance
        o += 0.5 * (Math.abs(q[h] - 0.22) + Math.abs(q[iI] - 0.19)) * 0.1;
        return o;
    }

    static String fmt(double[] s) {
        StringBuilder b = new StringBuilder();
        for (int j = 0; j < N; j++) b.append(ids[j].substring(5, 9)).append('=').append(String.format("%.4f ", s[j]));
        return b.append("q=").append(String.format("%.4f", s[N])).toString();
    }
}
