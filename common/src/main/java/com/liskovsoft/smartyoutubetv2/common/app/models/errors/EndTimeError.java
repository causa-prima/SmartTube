package com.liskovsoft.smartyoutubetv2.common.app.models.errors;

import android.content.Context;

import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.VideoFilterPresenter;

/**
 * Shown when the end time is reached or no video would end in time
 */
public class EndTimeError implements ErrorFragmentData {
    private final Context mContext;
    private final String mMessage;

    public EndTimeError(Context context) {
        mContext = context;
        mMessage = VideoFilterPresenter.instance(context).getEndTimeMessage();
    }

    @Override
    public void onAction() {
        VideoFilterPresenter.instance(mContext).show();
    }

    @Override
    public String getMessage() {
        return mMessage;
    }

    @Override
    public String getActionText() {
        return mContext.getString(R.string.end_time_change);
    }
}
