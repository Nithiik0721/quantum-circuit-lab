import java.util.*;
import java.util.function.Consumer;

/** Small pure-state circuit simulator. Wire q is bit q of a basis index. */
public class Quantum {
    record Complex(double re, double im) {
        Complex plus(Complex b) { return new Complex(re + b.re, im + b.im); }
        Complex times(Complex b) { return new Complex(re*b.re - im*b.im, re*b.im + im*b.re); }
        double probability() { return re*re + im*im; }
    }
    static final Complex ZERO = real(0), ONE = real(1);
    static Complex real(double x) { return new Complex(x, 0); }

    public static class Circuit {
        final int wires;
        private final List<Consumer<Complex[]>> operations = new ArrayList<>();
        public Circuit(int wires) {
            if (wires < 1 || wires > 16) throw new IllegalArgumentException("Use 1 to 16 wires");
            this.wires = wires;
        }
        private void wire(int q) {
            if (q < 0 || q >= wires) throw new IllegalArgumentException("Invalid wire " + q);
        }
        private Circuit matrix(int q, int controls, Complex a, Complex b, Complex c, Complex d) {
            wire(q);
            int bit = 1 << q;
            operations.add(state -> {
                for (int i = 0; i < state.length; i++) {
                    if ((i & bit) != 0 || (i & controls) != controls) continue;
                    Complex lo = state[i], hi = state[i | bit];
                    state[i] = a.times(lo).plus(b.times(hi));
                    state[i | bit] = c.times(lo).plus(d.times(hi));
                }
            });
            return this;
        }
        public Circuit h(int q) {
            double t = Math.sqrt(0.5);
            return matrix(q, 0, real(t), real(t), real(t), real(-t));
        }
        public Circuit x(int q) { return matrix(q, 0, ZERO, ONE, ONE, ZERO); }
        public Circuit phase(int q, double angle) {
            checkAngle(angle);
            return matrix(q, 0, ONE, ZERO, ZERO, new Complex(Math.cos(angle), Math.sin(angle)));
        }
        public Circuit ry(int q, double angle) {
            checkAngle(angle);
            double c = Math.cos(angle/2), s = Math.sin(angle/2);
            return matrix(q, 0, real(c), real(-s), real(s), real(c));
        }
        private void checkAngle(double angle) {
            if (!Double.isFinite(angle)) throw new IllegalArgumentException("Angle must be finite");
        }
        public Circuit cx(int control, int target) {
            return matrix(target, controlMask(control, target), ZERO, ONE, ONE, ZERO);
        }
        public Circuit cz(int control, int target) {
            return matrix(target, controlMask(control, target), ONE, ZERO, ZERO, real(-1));
        }
        private int controlMask(int control, int target) {
            wire(control);
            if (control == target) throw new IllegalArgumentException("Use distinct wires");
            return 1 << control;
        }
        public Complex[] run() {
            Complex[] state = new Complex[1 << wires];
            Arrays.fill(state, ZERO);
            state[0] = ONE;
            operations.forEach(op -> op.accept(state));
            return state;
        }
    }

    // Inverse-CDF measurement over independent preparations of the same final state.
    static int[] sample(Complex[] state, int shots, long seed) {
        if (shots < 0) throw new IllegalArgumentException("Shots must be nonnegative");
        double[] cumulative = new double[state.length];
        double total = 0;
        for (int i = 0; i < state.length; i++) cumulative[i] = total += state[i].probability();
        Random rng = new Random(seed);
        int[] counts = new int[state.length];
        for (int n = 0; n < shots; n++) {
            double draw = Math.min(rng.nextDouble()*total, Math.nextDown(total));
            int lo = 0, hi = state.length - 1;
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (draw < cumulative[mid]) hi = mid;
                else lo = mid + 1;
            }
            counts[lo]++;
        }
        return counts;
    }

    static Circuit ghz(int wires) {
        Circuit circuit = new Circuit(wires).h(0);
        for (int q = 1; q < wires; q++) circuit.cx(q-1, q);
        return circuit;
    }
    // Map the marked string to 11, phase flip with CZ, then undo the map.
    static void mark(Circuit c, int marked) {
        for (int q = 0; q < 2; q++) if ((marked & (1 << q)) == 0) c.x(q);
        c.cz(0, 1);
        for (int q = 0; q < 2; q++) if ((marked & (1 << q)) == 0) c.x(q);
    }
    static Circuit grover(int marked) {
        if (marked < 0 || marked > 3) throw new IllegalArgumentException("Target must be 0 through 3");
        Circuit c = new Circuit(2).h(0).h(1);
        mark(c, marked);
        c.h(0).h(1);
        mark(c, 0);
        return c.h(0).h(1);
    }
    static final String USAGE = "java Quantum [bell|ghz|grover] [shots=1000] [seed=42] [GHZ wires=3 or Grover target=2]";
    public static void main(String[] args) {
        try {
            String demo = args.length == 0 ? "bell" : args[0];
            if (demo.equals("--help")) { System.out.println(USAGE); return; }
            if (args.length > 4 || (demo.equals("bell") && args.length > 3))
                throw new IllegalArgumentException("Too many arguments");
            int shots = args.length > 1 ? Integer.parseInt(args[1]) : 1000;
            long seed = args.length > 2 ? Long.parseLong(args[2]) : 42;
            Circuit circuit = switch (demo) {
                case "bell" -> ghz(2);
                case "ghz" -> ghz(args.length > 3 ? Integer.parseInt(args[3]) : 3);
                case "grover" -> grover(args.length > 3 ? Integer.parseInt(args[3]) : 2);
                default -> throw new IllegalArgumentException("Unknown demo " + demo);
            };
            Complex[] state = circuit.run();
            int[] counts = sample(state, shots, seed);
            System.out.printf("%s | %d shots | seed %d%n", demo, shots, seed);
            System.out.println("basis   probability    count   sampled frequency");
            for (int i = 0; i < state.length; i++) {
                double p = state[i].probability();
                if (p == 0 && counts[i] == 0) continue;
                String bits = Integer.toBinaryString(i | state.length).substring(1);
                int bars = shots == 0 ? 0 : (int)Math.round(32.0*counts[i]/shots);
                System.out.printf(Locale.ROOT, "%s      %8.4f%%  %7d   %s%n", bits, 100*p, counts[i], "#".repeat(bars));
            }
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.err.println(USAGE);
            System.exit(2);
        }
    }
}
