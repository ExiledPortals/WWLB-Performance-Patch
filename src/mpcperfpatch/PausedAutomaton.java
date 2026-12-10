package mpcperfpatch;

import com.fs.starfarer.api.impl.campaign.terrain.HyperspaceAutomaton;
import com.fs.starfarer.api.util.IntervalUtil;

final class PausedAutomaton extends HyperspaceAutomaton {

    private HyperspaceAutomaton realAutomaton;
    private int[][] emptyCells;

    PausedAutomaton() {
        super(1, 1, 1f, 1f);
    }

    void pause(HyperspaceAutomaton automaton) {
        realAutomaton = automaton;
        int[][] realCells = automaton.getCells();
        if (emptyCells == null || emptyCells.length != realCells.length || emptyCells[0].length != realCells[0].length) {
            emptyCells = new int[realCells.length][realCells[0].length];
        }
    }

    HyperspaceAutomaton resume() {
        HyperspaceAutomaton resumed = realAutomaton;
        realAutomaton = null;
        return resumed;
    }

    @Override
    public void advance(float days) {
    }

    @Override
    public int[][] getCells() {
        return emptyCells;
    }

    @Override
    public IntervalUtil getInterval() {
        return realAutomaton.getInterval();
    }

    @Override
    public void setLive(float fraction) {
    }
}
