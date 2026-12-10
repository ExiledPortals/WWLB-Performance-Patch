package mpcperfpatch;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.impl.campaign.terrain.HyperspaceAutomaton;
import com.fs.starfarer.api.impl.campaign.terrain.HyperspaceTerrainPlugin;

import java.util.Map;
import java.util.WeakHashMap;

public final class StormSimulationPause {

    private static final Map<Object, PausedAutomaton> PAUSED_BY_TERRAIN = new WeakHashMap<>();

    private StormSimulationPause() {
    }

    public static HyperspaceAutomaton begin(HyperspaceTerrainPlugin terrain, HyperspaceAutomaton automaton) {
        return begin(terrain, automaton, isPlayerElsewhere(terrain));
    }

    public static HyperspaceAutomaton end(HyperspaceAutomaton automaton) {
        if (automaton instanceof PausedAutomaton paused) {
            return paused.resume();
        }
        return automaton;
    }

    static HyperspaceAutomaton begin(Object terrain, HyperspaceAutomaton automaton, boolean playerElsewhere) {
        HyperspaceAutomaton realAutomaton = end(automaton);
        if (realAutomaton == null || !playerElsewhere) {
            return realAutomaton;
        }
        PausedAutomaton paused = PAUSED_BY_TERRAIN.computeIfAbsent(terrain, key -> new PausedAutomaton());
        paused.pause(realAutomaton);
        return paused;
    }

    private static boolean isPlayerElsewhere(HyperspaceTerrainPlugin terrain) {
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        SectorEntityToken terrainEntity = terrain.getEntity();
        if (playerFleet == null || terrainEntity == null) {
            return false;
        }
        LocationAPI terrainLocation = terrainEntity.getContainingLocation();
        return terrainLocation != null && playerFleet.getContainingLocation() != terrainLocation;
    }
}
