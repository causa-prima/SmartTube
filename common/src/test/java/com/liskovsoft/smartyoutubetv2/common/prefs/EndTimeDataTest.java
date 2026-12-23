package com.liskovsoft.smartyoutubetv2.common.prefs;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class EndTimeDataTest {
    private static final long MINUTE_MS = 60_000L;
    private static final int END = 1_350; // 22:30
    private TestData mData;

    @Before
    public void setUp() {
        AppPrefs.instance(RuntimeEnvironment.application).setData("TestData", "");
        mData = new TestData(RuntimeEnvironment.application);
    }

    @Test
    public void isOffByDefault() {
        assertFalse(mData.isActive());
        assertFalse(mData.isOver());
        assertFalse(mData.isResetNeeded());
        assertFalse(mData.isHidden(-1));
        assertEquals(0, mData.getLatestStartMs(10 * MINUTE_MS));
    }

    @Test
    public void keepsVideosThatEndInTime() {
        endAt(END, END - 10);

        assertFalse(mData.isHidden(10 * MINUTE_MS));
        assertTrue(mData.isHidden(10 * MINUTE_MS + 1));
    }

    @Test
    public void hidesUnknownLength() {
        endAt(END, END - 500);

        assertTrue(mData.isHidden(0));
        assertTrue(mData.isHidden(-1));
    }

    @Test
    public void latestStartDependsOnTheLength() {
        endAt(END, END - 500);

        assertEquals((END - 10) * MINUTE_MS, mData.getLatestStartMs(10 * MINUTE_MS));
    }

    @Test
    public void isOverFromTheEndTimeUntilTheReset() {
        endAt(END, END);
        assertTrue(mData.isOver());

        mData.mNowMs--;
        assertFalse(mData.isOver());

        endAt(END, END + 30);
        assertFalse(mData.isOver());
        assertTrue(mData.isResetNeeded());

        mData.mNowMs--;
        assertTrue(mData.isOver());
        assertFalse(mData.isResetNeeded());
    }

    @Test
    public void loadsEverythingAfterTheEndTime() {
        endAt(END, END);

        // The player still needs the next video
        assertFalse(mData.isHidden(10 * MINUTE_MS));
        assertTrue(mData.isLate(10 * MINUTE_MS));
    }

    @Test
    public void hidesNothingAfterTheReset() {
        endAt(END, END + 30);

        assertFalse(mData.isHidden(-1));
        assertEquals(0, mData.getLatestStartMs(10 * MINUTE_MS));
    }

    @Test
    public void resetDelayIsConfigurable() {
        mData.setResetDelayMinutes(60);
        endAt(END, END + 31);

        assertTrue(mData.isActive());
    }

    @Test
    public void offersQuartersOfTheNextTwelveHours() {
        endAt(EndTimeData.NO_END_TIME, 1_381); // 23:01
        List<Integer> times = mData.getAvailableTimes();

        assertEquals(EndTimeData.NO_END_TIME, (int) times.get(0));
        assertEquals(1_395, (int) times.get(1)); // 23:15
        assertEquals(1_440, (int) times.get(4)); // midnight
        assertEquals(49, times.size());

        endAt(EndTimeData.NO_END_TIME, 1_395);
        assertEquals("The current time makes no sense", 1_410, (int) mData.getAvailableTimes().get(1));
    }

    @Test
    public void pastTimeCannotBeSelectedAgain() {
        endAt(END, END + 5);

        // Still in effect, so it's shown as the current value
        List<Integer> times = mData.getAvailableTimes();
        assertEquals(1, times.indexOf(END));

        mData.setEndMinutes(times.get(2));
        assertEquals(END + 15, mData.getEndMinutes());
        assertFalse(mData.getAvailableTimes().contains(END));
        assertEquals("No duplicates", 49, mData.getAvailableTimes().size());

        endAt(END, END + 30);
        assertFalse("Reset", mData.getAvailableTimes().contains(END));
    }

    @Test
    public void unsetEndTimeIsRestored() {
        mData.setResetDelayMinutes(60);
        ShadowLooper.runUiThreadTasks(); // the data is saved with a delay

        TestData restored = new TestData(RuntimeEnvironment.application);

        assertEquals(60, restored.getResetDelayMinutes());
        assertEquals(EndTimeData.NO_END_TIME, restored.getEndMinutes());
        assertFalse(restored.isResetNeeded());
    }

    private void endAt(int endMinutes, int nowMinutes) {
        mData.setEndMinutes(endMinutes);
        mData.mNowMs = nowMinutes * MINUTE_MS;
    }

    private static class TestData extends EndTimeData {
        private long mNowMs;

        private TestData(Context context) {
            super(context);
        }

        @Override
        long getNowMs() {
            return mNowMs;
        }
    }
}
