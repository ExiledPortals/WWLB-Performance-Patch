package mpcperfpatch;

import com.fs.starfarer.api.impl.campaign.terrain.HyperspaceAutomaton;

public final class StormSimulationPauseTest {

    public static void main(String[] args) {
        playerInSystemKeepsRealAutomaton();
        playerElsewhereSwapsInPausedAutomatonAndEndRestores();
        pausedAutomatonDoesNotAdvanceTheRealOne();
        strandedPausedAutomatonIsUnwrappedOnNextBegin();
        oneStandInPerTerrain();
        System.out.println("StormSimulationPause checks passed");
    }

    private static void playerInSystemKeepsRealAutomaton() {
        HyperspaceAutomaton real = new HyperspaceAutomaton(20, 10, 1f, 1.5f);
        check(StormSimulationPause.begin(new Object(), real, false) == real, "player in system keeps the real automaton");
    }

    private static void playerElsewhereSwapsInPausedAutomatonAndEndRestores() {
        HyperspaceAutomaton real = new HyperspaceAutomaton(20, 10, 1f, 1.5f);
        HyperspaceAutomaton swapped = StormSimulationPause.begin(new Object(), real, true);
        check(swapped != real, "player elsewhere swaps in a stand-in");
        check(swapped.getInterval() == real.getInterval(), "stand-in shares the real interval");
        int[][] cells = swapped.getCells();
        check(cells.length == 20 && cells[0].length == 10, "stand-in cells match the real grid size");
        for (int[] column : cells) {
            for (int cell : column) {
                check(cell == 0, "stand-in reports no live storm cells");
            }
        }
        check(StormSimulationPause.end(swapped) == real, "end restores the real automaton");
        check(StormSimulationPause.end(real) == real, "end leaves a real automaton alone");
    }

    private static void pausedAutomatonDoesNotAdvanceTheRealOne() {
        HyperspaceAutomaton real = new HyperspaceAutomaton(20, 10, 1f, 1.5f);
        int[][] cellsBefore = real.getCells();
        float elapsedBefore = real.getInterval().getElapsed();
        HyperspaceAutomaton swapped = StormSimulationPause.begin(new Object(), real, true);
        swapped.advance(5f);
        StormSimulationPause.end(swapped);
        check(real.getCells() == cellsBefore, "real cells untouched while paused");
        check(real.getInterval().getElapsed() == elapsedBefore, "real interval untouched while paused");
    }

    private static void strandedPausedAutomatonIsUnwrappedOnNextBegin() {
        Object terrain = new Object();
        HyperspaceAutomaton real = new HyperspaceAutomaton(20, 10, 1f, 1.5f);
        HyperspaceAutomaton stranded = StormSimulationPause.begin(terrain, real, true);
        check(StormSimulationPause.begin(terrain, stranded, false) == real, "a stand-in left in place is unwrapped");
    }

    private static void oneStandInPerTerrain() {
        Object terrain = new Object();
        HyperspaceAutomaton real = new HyperspaceAutomaton(20, 10, 1f, 1.5f);
        HyperspaceAutomaton first = StormSimulationPause.begin(terrain, real, true);
        StormSimulationPause.end(first);
        HyperspaceAutomaton second = StormSimulationPause.begin(terrain, real, true);
        StormSimulationPause.end(second);
        check(first == second, "each terrain reuses its stand-in");
    }

    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new AssertionError(what);
        }
    }
}
