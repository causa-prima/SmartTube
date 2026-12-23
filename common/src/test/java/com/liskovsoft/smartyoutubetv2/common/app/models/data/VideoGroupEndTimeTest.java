package com.liskovsoft.smartyoutubetv2.common.app.models.data;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.sharedutils.prefs.GlobalPreferences;
import com.liskovsoft.smartyoutubetv2.common.prefs.EndTimeData;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.liskovsoft.smartyoutubetv2.common.app.models.data.FakeHelper.fake;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class VideoGroupEndTimeTest {
    private static final long MINUTE_MS = 60_000L;
    private EndTimeData mData;

    @Before
    public void setUp() {
        GlobalPreferences.instance(RuntimeEnvironment.application);
        mData = EndTimeData.instance(RuntimeEnvironment.application);
    }

    @After
    public void tearDown() {
        mData.setEndMinutes(EndTimeData.NO_END_TIME);
    }

    @Test
    public void homeContainsOnlyVideosThatEndInTime() {
        endIn(20);
        VideoGroup group = createGroup(MediaGroup.TYPE_HOME);

        assertEquals(1, group.getSize());
        assertEquals("short", group.get(0).videoId);
    }

    @Test
    public void loadedVideosBecomeLate() {
        VideoGroup group = createGroup(MediaGroup.TYPE_HOME);
        assertFalse(group.get(1).isLate());

        endIn(20);

        assertFalse(group.get(0).isLate());
        assertTrue(group.get(1).isLate());
        assertTrue("Unknown length", group.get(2).isLate());
        assertTrue(group.get(0).getLatestStartMs() > System.currentTimeMillis());
        assertEquals("The group stays complete", 3, group.getSize());
    }

    @Test
    public void historyIsUntouched() {
        endIn(20);
        VideoGroup group = createGroup(MediaGroup.TYPE_HISTORY);

        assertEquals(3, group.getSize());
        assertFalse(group.get(1).isLate());
        assertEquals(0, group.get(1).getLatestStartMs());
    }

    @Test
    public void groupIsFilteredOnlyWhileTheEndTimeIsActive() {
        assertFalse(createGroup(MediaGroup.TYPE_HOME).isFiltered());

        endIn(20);

        assertTrue(createGroup(MediaGroup.TYPE_HOME).isFiltered());
        assertFalse(createGroup(MediaGroup.TYPE_HISTORY).isFiltered());
    }

    @Test
    public void suggestionsAreFilteredOnDemand() {
        VideoGroup group = createGroup(MediaGroup.TYPE_SUGGESTIONS);
        endIn(20);
        assertFalse(group.get(1).isLate());

        group.makeFilterable();

        assertEquals(1, group.getSize());
    }

    @Test
    public void continuationButtonIsNeverLate() {
        VideoGroup group = createGroup(MediaGroup.TYPE_HOME, fake(MediaItem.class, "getChannelId", "channel", "getTitle", "More"));
        endIn(5);

        assertFalse(group.get(0).isLate());
        assertEquals(0, group.get(0).getLatestStartMs());
    }

    @Test
    public void likedMusicStaysComplete() {
        endIn(20);
        VideoGroup group = createGroup(MediaGroup.TYPE_MUSIC,
                createItem("long", 60 * MINUTE_MS, "getPlaylistId", Video.PLAYLIST_LIKED_MUSIC));

        assertEquals(1, group.getSize());
        assertFalse(group.get(0).isLate());
        assertEquals(0, group.get(0).getLatestStartMs());
    }

    @Test
    public void metadataWithoutLengthKeepsTheKnownOne() {
        Video video = createGroup(MediaGroup.TYPE_HOME).get(0);

        video.sync(fake(MediaItemMetadata.class));

        assertEquals(10 * MINUTE_MS, video.getDurationMs());

        video.sync(fake(MediaItemMetadata.class, "getDurationMs", 20 * MINUTE_MS));

        assertEquals(20 * MINUTE_MS, video.getDurationMs());
    }

    private void endIn(int minutes) {
        mData.setEndMinutes((int) (System.currentTimeMillis() / MINUTE_MS) + minutes);
    }

    private static VideoGroup createGroup(int type) {
        return createGroup(type, createItem("short", 10 * MINUTE_MS), createItem("long", 60 * MINUTE_MS), createItem("live", -1));
    }

    private static VideoGroup createGroup(int type, MediaItem... items) {
        return VideoGroup.from(fake(MediaGroup.class, "getType", type, "getMediaItems", Arrays.asList(items)));
    }

    private static MediaItem createItem(String videoId, long durationMs, Object... values) {
        List<Object> result = new ArrayList<>(Arrays.asList(values));
        result.addAll(Arrays.asList("getVideoId", videoId, "getTitle", videoId, "getDurationMs", durationMs));
        return fake(MediaItem.class, result.toArray());
    }
}
