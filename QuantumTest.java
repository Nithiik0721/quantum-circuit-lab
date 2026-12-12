import java.util.Arrays;

public class QuantumTest {
    static int checks;
    static void check(boolean value, String label) {
        if (!value) throw new AssertionError(label);
        checks++;
    }
    static void near(double actual, double expected, String label) {
        check(Math.abs(actual - expected) < 1e-12, label + ": got " + actual);
    }
    static void rejects(Runnable operation) {
        try { operation.run(); }
        catch (IllegalArgumentException ok) { checks++; return; }
        throw new AssertionError("Expected input rejection");
    }
    public static void main(String[] args) {
        var phase = new Quantum.Circuit(1).h(0).phase(0, Math.PI / 2).run();
        near(phase[1].im(), Math.sqrt(.5), "imaginary amplitude");
        near(phase[1].re(), 0, "real amplitude");
        var interference = new Quantum.Circuit(1).h(0).phase(0, Math.PI).h(0).run();
        near(interference[1].probability(), 1, "H Z H gives X");
        var ordered = new Quantum.Circuit(3).x(2).cx(2, 0).run();
        near(ordered[5].probability(), 1, "q2 controls q0");
        near(new Quantum.Circuit(2).x(0).run()[1].probability(), 1, "q0 is low bit");
        for (int basis = 0; basis < 4; basis++) {
            var c = new Quantum.Circuit(2);
            if ((basis & 1) != 0) c.x(0);
            if ((basis & 2) != 0) c.x(1);
            c.h(1).ry(0, .7).phase(1, .3).cx(0, 1).cz(1, 0);
            var evolved = c.run();
            near(Arrays.stream(evolved).mapToDouble(Quantum.Complex::probability).sum(), 1, "unit norm");
            var reversed = c.cz(1, 0).cx(0, 1).phase(1, -.3).ry(0, -.7).h(1).run();
            for (int i = 0; i < 4; i++) {
                near(reversed[i].re(), i == basis ? 1 : 0, "inverse real");
                near(reversed[i].im(), 0, "inverse imaginary");
            }
            near(Quantum.grover(basis).run()[basis].probability(), 1, "Grover target");
        }
        var bell = Quantum.ghz(2).run();
        near(bell[0].re(), Math.sqrt(.5), "Bell 00 amplitude");
        near(bell[3].re(), Math.sqrt(.5), "Bell 11 amplitude");
        var ghz = Quantum.ghz(5).run();
        near(ghz[0].probability(), .5, "GHZ zero");
        near(ghz[31].probability(), .5, "GHZ one");
        var counts = Quantum.sample(bell, 10000, 42);
        check(counts[1] + counts[2] == 0, "Bell correlations");
        check(Arrays.stream(counts).sum() == 10000, "every shot counted");
        check(Math.abs(counts[0] - 5000) < 300, "sampled balance");
        check(Arrays.equals(counts, Quantum.sample(bell, 10000, 42)), "seed reproducibility");
        check(Arrays.stream(Quantum.sample(bell, 0, 1)).sum() == 0, "zero shots");
        rejects(() -> new Quantum.Circuit(17));
        rejects(() -> new Quantum.Circuit(2).cx(0, 0));
        rejects(() -> new Quantum.Circuit(2).h(-1));
        rejects(() -> new Quantum.Circuit(2).phase(1, Double.NaN));
        rejects(() -> Quantum.sample(bell, -1, 0));
        System.out.println(checks + " checks passed");
    }
}
