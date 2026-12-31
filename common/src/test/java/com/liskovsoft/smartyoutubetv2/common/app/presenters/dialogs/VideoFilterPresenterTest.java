package com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs;

import com.liskovsoft.sharedutils.helpers.DateHelper;
import com.liskovsoft.sharedutils.prefs.GlobalPreferences;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.prefs.EndTimeData;
import com.liskovsoft.smartyoutubetv2.common.prefs.VideoLengthData;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class VideoFilterPresenterTest {
    @Before
    public void setUp() {
        GlobalPreferences.instance(RuntimeEnvironment.application);
    }

    @After
    public void tearDown() {
        setLimits(VideoLengthData.NO_LIMIT, VideoLengthData.NO_LIMIT);
        EndTimeData.instance(RuntimeEnvironment.application).setEndMinutes(EndTimeData.NO_END_TIME);
    }

    @Test
    public void labelContainsAllActiveFilters() {
        assertEquals("", getLabel());
        assertFalse(VideoGroup.isAnyFilterActive());

        int endMinutes = (int) (System.currentTimeMillis() / 60_000) + 60;
        EndTimeData.instance(RuntimeEnvironment.application).setEndMinutes(endMinutes);
        String endTime = DateHelper.toShortTime(endMinutes * 60_000L);

        assertEquals(endTime, getLabel());
        assertTrue(VideoGroup.isAnyFilterActive());
        assertEquals(endTime + "\n10–30", getLabel(10, 30));

        EndTimeData.instance(RuntimeEnvironment.application).setEndMinutes(endMinutes - 200);

        assertEquals("10–30", getLabel());
        assertTrue(VideoGroup.isAnyFilterActive());

        VideoLengthData.instance(RuntimeEnvironment.application).setFilterEnabled(false);

        assertEquals("The limits are kept", "", getLabel());
        assertFalse(VideoGroup.isAnyFilterActive());
    }

    @Test
    public void labelDescribesTheLimits() {
        assertEquals("10–30", getLabel(10, 30));
        assertEquals("≥10", getLabel(10, VideoLengthData.NO_LIMIT));
        assertEquals("≤30", getLabel(VideoLengthData.NO_LIMIT, 30));
    }

    private static String getLabel(int min, int max) {
        setLimits(min, max);
        return getLabel();
    }

    private static String getLabel() {
        return VideoFilterPresenter.instance(RuntimeEnvironment.application).getLabel();
    }

    private static void setLimits(int min, int max) {
        VideoLengthData data = VideoLengthData.instance(RuntimeEnvironment.application);
        data.setMinMinutes(min);
        data.setMaxMinutes(max);
    }
}
