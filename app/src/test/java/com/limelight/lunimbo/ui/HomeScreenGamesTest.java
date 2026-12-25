package com.limelight.lunimbo.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class HomeScreenGamesTest {

    private static HomeScreenGames.Recent game(String pc, int id) {
        HomeScreenGames.Recent r = new HomeScreenGames.Recent();
        r.pcUuid = pc;
        r.appId = id;
        r.appName = "Game " + id;
        return r;
    }

    @Test
    public void newGameGoesFirst() {
        List<HomeScreenGames.Recent> list = new ArrayList<>();
        list.add(game("pc", 1));
        list.add(game("pc", 2));
        List<HomeScreenGames.Recent> merged = HomeScreenGames.mergeRecent(list, game("pc", 3), null);
        assertEquals(3, merged.size());
        assertEquals(3, merged.get(0).appId);
        assertEquals(1, merged.get(1).appId);
    }

    @Test
    public void replayedGameMovesToFrontWithoutDuplicates() {
        List<HomeScreenGames.Recent> list = new ArrayList<>();
        list.add(game("pc", 1));
        list.add(game("pc", 2));
        list.add(game("other", 2));
        List<HomeScreenGames.Recent> merged = HomeScreenGames.mergeRecent(list, game("pc", 2), null);
        assertEquals(3, merged.size());
        assertEquals("pc:2", merged.get(0).key());
        assertEquals("pc:1", merged.get(1).key());
        assertEquals("other:2", merged.get(2).key());
    }

    @Test
    public void oldestFallsOffAndIsReported() {
        List<HomeScreenGames.Recent> list = new ArrayList<>();
        for (int i = 1; i <= HomeScreenGames.MAX_RECENTS; i++) {
            list.add(game("pc", i));
        }
        List<HomeScreenGames.Recent> dropped = new ArrayList<>();
        List<HomeScreenGames.Recent> merged = HomeScreenGames.mergeRecent(list, game("pc", 99), dropped);
        assertEquals(HomeScreenGames.MAX_RECENTS, merged.size());
        assertEquals(1, dropped.size());
        assertEquals(HomeScreenGames.MAX_RECENTS, dropped.get(0).appId);
    }
}
