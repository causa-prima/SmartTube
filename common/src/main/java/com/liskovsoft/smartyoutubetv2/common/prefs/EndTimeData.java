package com.liskovsoft.smartyoutubetv2.common.prefs;

import android.content.Context;

import com.liskovsoft.smartyoutubetv2.common.prefs.common.DataSaverBase;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Hides videos that would end after the specified time if they were started right now.<br/>
 * The end time is stored in minutes since the epoch.
 */
public class EndTimeData extends DataSaverBase {
    public static final int NO_END_TIME = 0;
    public static final List<Integer> RESET_DELAYS_MINUTES = Collections.unmodifiableList(Arrays.asList(15, 30, 60, 120));
    private static final long ALWAYS_LATE = 1;
    private static final int STEP_MINUTES = 15;
    private static final int MAX_STEPS = 12 * 60 / STEP_MINUTES;
    private static EndTimeData sInstance;

    EndTimeData(Context context) {
        super(context, true);
    }

    public static EndTimeData instance(Context context) {
        if (sInstance == null) {
            sInstance = new EndTimeData(context.getApplicationContext());
        }

        return sInstance;
    }

    public int getEndMinutes() {
        return Math.max(getInt(0, NO_END_TIME), NO_END_TIME); // -1 if a time that was never set is restored
    }

    public void setEndMinutes(int minutes) {
        setInt(0, minutes);
    }

    public int getActiveEndMinutes() {
        return isActive() ? getEndMinutes() : NO_END_TIME;
    }

    /**
     * How long the end time stays in effect after it's reached
     */
    public int getResetDelayMinutes() {
        return getInt(1, 30);
    }

    public void setResetDelayMinutes(int minutes) {
        setInt(1, minutes);
    }

    /**
     * The disabled state and the quarters of the next hours. A past time is present only as long as it's in effect.<br/>
     * Don't cache: the list depends on the clock and on the selected time.
     */
    public List<Integer> getAvailableTimes() {
        List<Integer> result = new ArrayList<>();
        result.add(NO_END_TIME);

        int selectedMinutes = getActiveEndMinutes();
        int nextMinutes = ((int) TimeUnit.MILLISECONDS.toMinutes(getNowMs()) / STEP_MINUTES + 1) * STEP_MINUTES;

        if (selectedMinutes != NO_END_TIME && selectedMinutes < nextMinutes) {
            result.add(selectedMinutes);
        }

        for (int i = 0; i < MAX_STEPS; i++) {
            result.add(nextMinutes + i * STEP_MINUTES);
        }

        return result;
    }

    public boolean isActive() {
        return getEndMinutes() != NO_END_TIME && getNowMs() < TimeUnit.MINUTES.toMillis(getEndMinutes() + getResetDelayMinutes());
    }

    /**
     * The end time is reached but not reset yet
     */
    public boolean isOver() {
        return isActive() && getNowMs() >= TimeUnit.MINUTES.toMillis(getEndMinutes());
    }

    public boolean isResetNeeded() {
        return getEndMinutes() != NO_END_TIME && !isActive();
    }

    /**
     * NOTE: hides nothing after the end time. The sections aren't loaded anymore but the player still needs the next video.
     * @param durationMs zero or negative if the length is unknown (streams, mixes, playlists etc)
     */
    public boolean isHidden(long durationMs) {
        return isLate(durationMs) && !isOver();
    }

    /**
     * The video would end after the end time if it was started right now
     */
    public boolean isLate(long durationMs) {
        long latestStartMs = getLatestStartMs(durationMs);
        return latestStartMs != 0 && getNowMs() > latestStartMs;
    }

    /**
     * @return zero if there is no limit
     */
    public long getLatestStartMs(long durationMs) {
        if (!isActive()) {
            return 0;
        }

        return durationMs > 0 ? TimeUnit.MINUTES.toMillis(getEndMinutes()) - durationMs : ALWAYS_LATE;
    }

    long getNowMs() {
        return System.currentTimeMillis();
    }
}
