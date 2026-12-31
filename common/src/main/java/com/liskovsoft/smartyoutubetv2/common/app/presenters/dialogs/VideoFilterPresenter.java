package com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs;

import android.content.Context;
import android.text.TextUtils;

import com.liskovsoft.sharedutils.helpers.DateHelper;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionStepper;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.EndTimeData;
import com.liskovsoft.smartyoutubetv2.common.prefs.VideoLengthData;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class VideoFilterPresenter extends BasePresenter<Void> {
    private final VideoLengthData mVideoLengthData;
    private final EndTimeData mEndTimeData;
    private boolean mIsChanged;

    private VideoFilterPresenter(Context context) {
        super(context);
        mVideoLengthData = VideoLengthData.instance(context);
        mEndTimeData = EndTimeData.instance(context);
    }

    public static VideoFilterPresenter instance(Context context) {
        return new VideoFilterPresenter(context);
    }

    public void show() {
        AppDialogPresenter dialogPresenter = AppDialogPresenter.instance(getContext());

        // The first limit turns the filter on
        if (mVideoLengthData.hasLimits()) {
            appendState(dialogPresenter);
        }

        List<Integer> minLimits = new ArrayList<>(VideoLengthData.LIMITS_MINUTES);
        minLimits.add(0, VideoLengthData.NO_LIMIT);
        appendLimit(dialogPresenter, R.string.video_filter_min, minLimits, true);

        List<Integer> maxLimits = new ArrayList<>(VideoLengthData.LIMITS_MINUTES);
        maxLimits.add(VideoLengthData.NO_LIMIT);
        appendLimit(dialogPresenter, R.string.video_filter_max, maxLimits, false);

        dialogPresenter.appendSingleSwitch(UiOptionItem.from(getContext().getString(R.string.video_filter_hide_unknown), option -> {
            mVideoLengthData.setHideUnknownLengthEnabled(option.isSelected());
            mIsChanged = true;
        }, mVideoLengthData.isHideUnknownLengthEnabled()));

        appendEndTime(dialogPresenter);
        appendResetDelay(dialogPresenter);

        dialogPresenter.showDialog(getContext().getString(R.string.video_filter), () -> {
            if (mIsChanged) {
                refreshSection();
            }
        });
    }

    /**
     * Turns the length filter on/off using the last limits
     */
    public void toggleLengthFilter() {
        if (!mVideoLengthData.hasLimits()) {
            show();
            return;
        }

        mVideoLengthData.setFilterEnabled(!mVideoLengthData.isFilterEnabled());
        refreshSection();
    }

    public void disableLengthFilter() {
        mVideoLengthData.setFilterEnabled(false);
        refreshSection();
    }

    /**
     * Short description of the active filters. Every filter has its own line. Empty if nothing is active.
     */
    public String getLabel() {
        List<String> lines = new ArrayList<>();

        if (mEndTimeData.isActive()) {
            lines.add(formatEndTime());
        }

        if (mVideoLengthData.isFilterEnabled()) {
            lines.add(getLimitsLabel());
        }

        return TextUtils.join("\n", lines);
    }

    public String getEndTimeMessage() {
        return getContext().getString(mEndTimeData.isOver() ? R.string.end_time_over : R.string.end_time_nothing_fits, formatEndTime());
    }

    /**
     * Limits in minutes e.g. 10–30
     */
    private String getLimitsLabel() {
        int min = mVideoLengthData.getMinMinutes();
        int max = mVideoLengthData.getMaxMinutes();

        if (min != VideoLengthData.NO_LIMIT && max != VideoLengthData.NO_LIMIT) {
            return min + "–" + max;
        }

        return min != VideoLengthData.NO_LIMIT ? "≥" + min : "≤" + max;
    }

    /**
     * @param limits ordered from the lowest to the highest one, contains the disabled state
     */
    private void appendLimit(AppDialogPresenter dialogPresenter, int titleResId, List<Integer> limits, boolean isMin) {
        dialogPresenter.appendStepper(getContext().getString(titleResId), new OptionStepper() {
            @Override
            public int getCount() {
                return limits.size();
            }

            @Override
            public int getIndex() {
                return limits.indexOf(getMinutes());
            }

            @Override
            public void setIndex(int index) {
                if (isMin) {
                    mVideoLengthData.setMinMinutes(limits.get(index));
                } else {
                    mVideoLengthData.setMaxMinutes(limits.get(index));
                }
                mIsChanged = true;
            }

            @Override
            public CharSequence getTitle() {
                return getMinutes() == VideoLengthData.NO_LIMIT ? getContext().getString(R.string.option_disabled) :
                        getContext().getString(R.string.video_filter_minutes, getMinutes());
            }

            private int getMinutes() {
                return isMin ? mVideoLengthData.getMinMinutes() : mVideoLengthData.getMaxMinutes();
            }
        });
    }

    private void appendEndTime(AppDialogPresenter dialogPresenter) {
        dialogPresenter.appendStepper(getContext().getString(R.string.end_time), new OptionStepper() {
            @Override
            public int getCount() {
                return mEndTimeData.getAvailableTimes().size();
            }

            @Override
            public int getIndex() {
                return mEndTimeData.getAvailableTimes().indexOf(mEndTimeData.getActiveEndMinutes());
            }

            @Override
            public void setIndex(int index) {
                mEndTimeData.setEndMinutes(mEndTimeData.getAvailableTimes().get(index));
                mIsChanged = true;
            }

            @Override
            public CharSequence getTitle() {
                if (mEndTimeData.getActiveEndMinutes() == EndTimeData.NO_END_TIME) {
                    return getContext().getString(R.string.option_disabled);
                }

                return mEndTimeData.isOver() ? getContext().getString(R.string.end_time_reached, formatEndTime()) : formatEndTime();
            }
        });
    }

    private void appendResetDelay(AppDialogPresenter dialogPresenter) {
        dialogPresenter.appendStepper(getContext().getString(R.string.end_time_reset_delay), new OptionStepper() {
            @Override
            public int getCount() {
                return EndTimeData.RESET_DELAYS_MINUTES.size();
            }

            @Override
            public int getIndex() {
                return EndTimeData.RESET_DELAYS_MINUTES.indexOf(mEndTimeData.getResetDelayMinutes());
            }

            @Override
            public void setIndex(int index) {
                mEndTimeData.setResetDelayMinutes(EndTimeData.RESET_DELAYS_MINUTES.get(index));
            }

            @Override
            public CharSequence getTitle() {
                return getContext().getString(R.string.video_filter_minutes, mEndTimeData.getResetDelayMinutes());
            }
        });
    }

    private String formatEndTime() {
        return DateHelper.toShortTime(TimeUnit.MINUTES.toMillis(mEndTimeData.getEndMinutes()));
    }

    private void appendState(AppDialogPresenter dialogPresenter) {
        dialogPresenter.appendStepper(getContext().getString(R.string.video_filter_state), new OptionStepper() {
            @Override
            public int getCount() {
                return mVideoLengthData.hasLimits() ? 2 : 1; // the filter does nothing without the limits
            }

            @Override
            public int getIndex() {
                return mVideoLengthData.isFilterEnabled() ? 1 : 0;
            }

            @Override
            public void setIndex(int index) {
                mVideoLengthData.setFilterEnabled(index == 1);
                mIsChanged = true;
            }

            @Override
            public CharSequence getTitle() {
                return getContext().getString(mVideoLengthData.isFilterEnabled() ? R.string.video_filter_on : R.string.video_filter_off);
            }
        });
    }

    private void refreshSection() {
        BrowsePresenter browsePresenter = BrowsePresenter.instance(getContext());

        if (browsePresenter.isSectionFilterable()) {
            browsePresenter.refresh(false);
        }
    }
}
