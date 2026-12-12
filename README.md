# Quantum circuit lab

## Launch the local studio on Mac

1. Expand the ZIP in Finder and open the quantum-studio folder.
2. With a JDK 17 or later already available, double-click Start.command. Alternatively, type `bash ` in Terminal, drag Start.command into the window and press Return.
3. Keep Terminal open. The launcher prints a local address and opens it in your browser. If the browser stays closed, copy the complete printed URL. Press Control-C in Terminal to stop.

The server chooses an available port on 127.0.0.1. All scripts and styles ship in the web folder. No package manager, external fonts, or network service is required.

Pick Bell, GHZ, Grover or Custom. Change the seed, shot count, register width or marked state, then select **Run circuit**. Mint bars show exact probabilities and lavender bars show measured frequencies. Counts appear at right. In Custom, enter one gate per line. The studio supports up to 8 wires, 128 gates and 65,536 shots per run.

To start manually from the project directory, run:

```sh
javac -d out Quantum.java Studio.java
java -cp out Studio
```

## CLI and tests

From this folder with a JDK 17 or later, launch the Bell circuit directly:

```sh
java Quantum.java bell 1000 42
```

Compile the simulator and test suite to run the other experiments:

```sh
javac -d out Quantum.java QuantumTest.java
java -cp out QuantumTest
java -cp out Quantum ghz 1000 42 5
java -cp out Quantum grover 1000 42 2
```

The first two numbers are shots and random seed. The optional final integer selects GHZ register width or Grover's marked basis index (0–3). Zero shots prints just the theoretical distribution with zero counts. Each bar shows the sampled fraction on a 32-character scale.

## Experiments

- **Bell.** H on wire 0 followed by CX from 0 to 1 prepares equal amplitudes on 00 and 11. Each has probability 1/2. With 1,000 shots and seed 42, the counts are 465 and 535.
- **GHZ.** Extend Bell by chaining CX gates along the register. All measured bits agree even though each bit individually has equal odds.
- **Grover.** Search four basis states with one oracle call. X gates map the chosen string to 11, CZ reverses its phase, and the X gates undo the mapping. Hadamards surrounding a phase flip on 00 implement inversion about the mean up to a global sign. One iteration moves all probability onto the target. Try targets 0 through 3.

## Build a circuit

```java
var circuit = new Quantum.Circuit(2).ry(0, Math.PI / 2).phase(0, Math.PI / 2).cx(0, 1);
var state = circuit.run();
System.out.println(state[3]); // amplitude of |11>, approximately 0 + 0.7071i
```

Each run starts in the all-zero state. Wire 0 is the rightmost printed bit. Gates update pairs of complex amplitudes in place. The engine supports H, X, phase and Y rotation (angles in radians), controlled X and controlled Z. It validates wire indices, control/target distinctness and finite angles when building a circuit.

The probability column uses squared amplitude magnitudes in double precision. Seeded shots draw independently from the final cumulative distribution without changing the state. The model covers ideal pure states and final computational-basis readout. Noise, intermediate collapse and classical feedback are outside its scope.

A gate takes O(2^n) time with O(2^n) state storage. Sampling takes O(2^n + shots × n) time. The register limit is 16 wires. Tests cover inverse circuits on every two-wire basis state, interference, complex phase, ordering, Bell and GHZ correlations, all Grover targets, seeded sampling and input validation.
