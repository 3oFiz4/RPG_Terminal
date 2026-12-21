package com.adaptiverpg.engine;

import com.adaptiverpg.analytics.DifficultyProfile;
import com.adaptiverpg.analytics.PlayerSkillModel;
import com.adaptiverpg.analytics.SkillLevel;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AdaptiveWorldDirectorTest {

    @Test
    void strugglingPlayerReceivesMoreShrinesAndChestsThanApollyonPlayer() {
        AdaptiveWorldDirector director = new AdaptiveWorldDirector();

        PlayerSkillModel beginnerModel = new PlayerSkillModel(
            Map.of(SkillLevel.BEGINNER, 0.75, SkillLevel.INTERMEDIATE, 0.20, SkillLevel.ADVANCED, 0.05), 3
        );
        PlayerSkillModel expertModel = new PlayerSkillModel(
            Map.of(SkillLevel.BEGINNER, 0.02, SkillLevel.INTERMEDIATE, 0.08, SkillLevel.ADVANCED, 0.90), 8
        );

        var helpPlan = director.evaluate(DifficultyProfile.fromScalar(0.75), beginnerModel, 0.35, 1);
        var apollyonPlan = director.evaluate(DifficultyProfile.fromScalar(2.25), expertModel, 0.90, 0);

        assertEquals(AdaptiveWorldDirector.DirectiveMode.BANTUAN_PEMULA, helpPlan.mode());
        assertEquals(AdaptiveWorldDirector.DirectiveMode.UJIAN_APOLLYON, apollyonPlan.mode());
        assertTrue(helpPlan.shrineCount() > apollyonPlan.shrineCount());
        assertTrue(helpPlan.chestCount() > apollyonPlan.chestCount());
        assertTrue(apollyonPlan.baseEnemyCamps() > helpPlan.baseEnemyCamps());
        assertTrue(apollyonPlan.eliteAmbushRooms());
        assertFalse(helpPlan.eliteAmbushRooms());

        WorldMap easyMap = new WorldMap();
        easyMap.prepareStageWithDirector(3, helpPlan);
        easyMap.setStage(3, 2, 4);

        WorldMap hardMap = new WorldMap();
        hardMap.prepareStageWithDirector(3, apollyonPlan);
        hardMap.setStage(3, 2, 4);

        assertTrue(easyMap.countTiles(WorldMap.Tile.SHRINE) > hardMap.countTiles(WorldMap.Tile.SHRINE));
        assertTrue(easyMap.countTiles(WorldMap.Tile.TREASURE) > hardMap.countTiles(WorldMap.Tile.TREASURE));
        assertTrue(hardMap.countTiles(WorldMap.Tile.ENEMY_CAMP) > easyMap.countTiles(WorldMap.Tile.ENEMY_CAMP));
    }
}
