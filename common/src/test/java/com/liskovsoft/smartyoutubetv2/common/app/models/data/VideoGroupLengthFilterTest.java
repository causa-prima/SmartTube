package com.liskovsoft.smartyoutubetv2.common.app.models.data;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.sharedutils.prefs.GlobalPreferences;
import com.liskovsoft.smartyoutubetv2.common.prefs.VideoLengthData;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;

import static com.liskovsoft.smartyoutubetv2.common.app.models.data.FakeHelper.fake;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class VideoGroupLengthFilterTest {
    private static final long MINUTE_MS = 60_000L;
    private VideoLengthData mData;

    @Before
    public void setUp() {
        GlobalPreferences.instance(RuntimeEnvironment.application);
        mData = VideoLengthData.instance(RuntimeEnvironment.application);
        mData.setMinMinutes(10);
        mData.setMaxMinutes(30);
    }

    @After
    public void tearDown() {
        mData.setMinMinutes(VideoLengthData.NO_LIMIT);
        mData.setMaxMinutes(VideoLengthData.NO_LIMIT);
    }

    @Test
    public void homeContainsOnlyVideosWithinTheLimits() {
        VideoGroup group = createGroup(MediaGroup.TYPE_HOME);

        assertNull(group.findVideoById("short"));
        assertNotNull(group.findVideoById("medium"));
        assertNull(group.findVideoById("long"));
        assertNull(group.findVideoById("live"));
    }

    @Test
    public void homeIsUntouchedWhenTheFilterIsOff() {
        mData.setFilterEnabled(false);

        assertEquals(4, createGroup(MediaGroup.TYPE_HOME).getSize());
    }

    @Test
    public void otherSectionsAreUntouched() {
        for (int type : new int[] {MediaGroup.TYPE_HISTORY, MediaGroup.TYPE_USER_PLAYLISTS, MediaGroup.TYPE_MY_VIDEOS,
                MediaGroup.TYPE_SUGGESTIONS, MediaGroup.TYPE_SEARCH, MediaGroup.TYPE_CHANNEL, MediaGroup.TYPE_CHANNEL_UPLOADS,
                MediaGroup.TYPE_LIVE, MediaGroup.TYPE_SHORTS, MediaGroup.TYPE_PLAYBACK_QUEUE, MediaGroup.TYPE_NOTIFICATIONS}) {
            assertEquals("Type " + type, 4, createGroup(type).getSize());
        }
    }

    @Test
    public void discoveryPagesAndSubscriptionsAreFiltered() {
        for (int type : new int[] {MediaGroup.TYPE_SUBSCRIPTIONS, MediaGroup.TYPE_TRENDING, MediaGroup.TYPE_GAMING,
                MediaGroup.TYPE_MUSIC, MediaGroup.TYPE_NEWS, MediaGroup.TYPE_SPORTS, MediaGroup.TYPE_KIDS_HOME}) {
            assertEquals("Type " + type, 1, createGroup(type).getSize());
        }
    }

    @Test
    public void pinnedSectionIsUntouchedWhateverItContains() {
        BrowseSection pinned = new BrowseSection(12345, "Pinned", BrowseSection.TYPE_GRID, 0);

        assertEquals(4, VideoGroup.from(createMediaGroup(MediaGroup.TYPE_SUBSCRIPTIONS), pinned).getSize());
    }

    @Test
    public void filterCanBeEnabledForSuggestions() {
        VideoGroup group = createGroup(MediaGroup.TYPE_SUGGESTIONS);

        group.makeFilterable();

        assertEquals(1, group.getSize());
        assertNotNull(group.findVideoById("medium"));

        VideoGroup.from(group, createMediaGroup(MediaGroup.TYPE_SUGGESTIONS, "2"));

        assertEquals("Next page is filtered too", 2, group.getSize());
    }

    @Test
    public void homeKeepsTheContinuationButton() {
        MediaItem button = fake(MediaItem.class, "getChannelId", "channel", "getTitle", "More");
        MediaItem channel = fake(MediaItem.class, "getChannelId", "channel2", "getTitle", "Channel", "getCardImageUrl", "https://image");
        VideoGroup group = VideoGroup.from(fake(MediaGroup.class, "getType", MediaGroup.TYPE_HOME,
                "getMediaItems", Arrays.asList(button, channel)));

        assertEquals(1, group.getSize());
        assertEquals("More", group.get(0).getTitle());
    }

    private static VideoGroup createGroup(int type) {
        return VideoGroup.from(createMediaGroup(type));
    }

    private static MediaGroup createMediaGroup(int type) {
        return createMediaGroup(type, "");
    }

    private static MediaGroup createMediaGroup(int type, String idSuffix) {
        return fake(MediaGroup.class, "getType", type, "getMediaItems", Arrays.asList(
                createItem("short" + idSuffix, 5 * MINUTE_MS),
                createItem("medium" + idSuffix, 20 * MINUTE_MS),
                createItem("long" + idSuffix, 60 * MINUTE_MS),
                createItem("live" + idSuffix, -1)));
    }

    private static MediaItem createItem(String videoId, long durationMs) {
        return fake(MediaItem.class, "getVideoId", videoId, "getTitle", videoId, "getDurationMs", durationMs);
    }
}
