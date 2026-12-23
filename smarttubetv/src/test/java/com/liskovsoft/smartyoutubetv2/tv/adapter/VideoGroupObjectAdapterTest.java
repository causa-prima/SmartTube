package com.liskovsoft.smartyoutubetv2.tv.adapter;

import android.app.Application;

import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.Presenter;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.prefs.GlobalPreferences;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.prefs.EndTimeData;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class) // MainApplication loads native libraries
public class VideoGroupObjectAdapterTest {
    private static final int SHORT = 10;
    private static final int LONG = 60;
    private VideoGroupObjectAdapter mAdapter;

    @Before
    public void setUp() {
        GlobalPreferences.instance(RuntimeEnvironment.application);
        mAdapter = new VideoGroupObjectAdapter((Presenter) null);
    }

    @After
    public void tearDown() {
        EndTimeData.instance(RuntimeEnvironment.application).setEndMinutes(EndTimeData.NO_END_TIME);
    }

    @Test
    public void nextPageIsAppendedAfterRemovingLateVideos() throws Exception {
        VideoGroup group = createGroup(video("a", SHORT), video("late", LONG), video("b", SHORT));
        mAdapter.add(group);

        List<Integer> removed = new ArrayList<>();
        mAdapter.registerObserver(new ObjectAdapter.DataObserver() {
            @Override
            public void onItemRangeRemoved(int positionStart, int itemCount) {
                removed.add(positionStart);
            }
        });

        endIn(20);
        mAdapter.removeLate();
        assertEquals(Arrays.asList("a", "b"), getIds());
        assertEquals(Arrays.asList(1), removed);

        group.add(video("c", SHORT));
        mAdapter.add(group);

        assertEquals(Arrays.asList("a", "b", "c"), getIds());
        assertEquals("The group stays complete", 4, group.getSize());
    }

    @Test
    public void nextPageIsAppendedAfterRemovingAVideo() throws Exception {
        VideoGroup group = createGroup(video("a", SHORT), video("b", SHORT));
        mAdapter.add(group);
        mAdapter.remove(VideoGroup.from(new ArrayList<>(group.getVideos().subList(0, 1))));

        group.add(video("c", SHORT));
        mAdapter.add(group);

        assertEquals(Arrays.asList("b", "c"), getIds());
    }

    @Test
    public void groupsInTheSameRowAreContinuedSeparately() throws Exception {
        VideoGroup first = createGroup(video("a", SHORT));
        mAdapter.add(first);
        mAdapter.add(createGroup(video("b", SHORT), video("c", SHORT)));

        first.add(video("d", SHORT));
        mAdapter.add(first);

        assertEquals(Arrays.asList("a", "b", "c", "d"), getIds());
    }

    @Test
    public void queueWithVideosFromFilteredGroupStaysComplete() throws Exception {
        VideoGroup home = createGroup(video("late", LONG));
        mAdapter.add(VideoGroup.from(new ArrayList<>(home.getVideos())));

        endIn(20);
        mAdapter.removeLate();

        assertEquals(Arrays.asList("late"), getIds());
        assertEquals("Keep the group from being garbage collected", 1, home.getSize());
    }

    @Test
    public void continuationButtonIsRemovedTogetherWithTheLastVideo() throws Exception {
        VideoGroup group = createGroup(video("late", LONG), continuationButton());
        group.setType(MediaGroup.TYPE_HOME);
        mAdapter.add(group);

        endIn(20);
        mAdapter.removeLate();

        assertEquals(0, mAdapter.size());
    }

    @Test
    public void singleContinuationButtonIsKept() {
        VideoGroup group = createGroup(continuationButton());
        group.setType(MediaGroup.TYPE_HOME);
        mAdapter.add(group);

        endIn(20);
        mAdapter.removeLate();

        assertEquals(1, mAdapter.size());
    }

    private static void endIn(int minutes) {
        EndTimeData.instance(RuntimeEnvironment.application).setEndMinutes((int) (System.currentTimeMillis() / 60_000) + minutes);
    }

    private static VideoGroup createGroup(Video... videos) {
        VideoGroup group = VideoGroup.from(new ArrayList<>());
        for (Video video : videos) {
            group.add(video);
        }
        group.makeFilterable();
        return group;
    }

    private static Video continuationButton() {
        Video video = new Video();
        video.channelId = "channel";
        video.title = "More";
        return video;
    }

    private static Video video(String videoId, int minutes) throws Exception {
        Video video = new Video();
        video.videoId = videoId;
        video.title = videoId;
        Field duration = Video.class.getDeclaredField("durationMs");
        duration.setAccessible(true);
        duration.set(video, minutes * 60_000L);
        return video;
    }

    private List<String> getIds() {
        List<String> result = new ArrayList<>();
        for (Video video : mAdapter.getAll()) {
            result.add(video.videoId);
        }
        return result;
    }
}
