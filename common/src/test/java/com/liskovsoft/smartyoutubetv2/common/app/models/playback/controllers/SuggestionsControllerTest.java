package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import android.content.Context;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.sharedutils.prefs.GlobalPreferences;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Playlist;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SimpleMediaItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.misc.BrowseProcessorManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.EndTimeData;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowToast;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import io.reactivex.Observable;
import io.reactivex.disposables.Disposable;
import io.reactivex.disposables.Disposables;
import io.reactivex.subjects.PublishSubject;

import static com.liskovsoft.smartyoutubetv2.common.app.models.data.FakeHelper.fake;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class SuggestionsControllerTest {
    @Before
    public void setUp() {
        GlobalPreferences.instance(RuntimeEnvironment.application);
        Playlist.instance().clear();
    }

    @After
    public void tearDown() {
        Playlist.instance().clear();
        EndTimeData.instance(RuntimeEnvironment.application).setEndMinutes(EndTimeData.NO_END_TIME);
    }

    @Test
    public void mixAutoplayPrefersInMixItemOverSection() throws Exception {
        Video current = video("current", "RDxxxx");
        Video mixNext = video("mixNext", "RDxxxx");
        current.nextMediaItem = SimpleMediaItem.from(mixNext);

        TestController controller = new TestController(current);
        controller.onNewVideo(current);

        setField(controller, "mNextSectionVideo", video("section", null));

        assertEquals("mixNext", controller.getNext().videoId);
    }

    @Test
    public void endTimeMessageIsShownOnceAfterTheVideo() {
        endIn(-1);
        TestController controller = new TestController(video("current", null));
        controller.onNewVideo(controller.getVideo());
        controller.onControlsShown(true);
        assertEquals("Paused", 0, ShadowToast.shownToastCount());

        controller.onPlaybackStopped();
        controller.onControlsShown(true);
        assertEquals(1, ShadowToast.shownToastCount());
        assertTrue(ShadowToast.getTextOfLatestToast().startsWith("You wanted to stop"));
    }

    @Test
    public void endTimeMessageIsNotShownForTheNextVideo() {
        endIn(20);
        TestController controller = new TestController(video("current", null));
        controller.onPlaybackStopped();
        controller.onNewVideo(controller.getVideo());
        endIn(-1);
        controller.onControlsShown(true);

        assertEquals(0, ShadowToast.shownToastCount());
    }

    @Test
    public void endTimeMessageIsNotShownWhenTheVideoIsPlayedAgain() {
        endIn(20);
        TestController controller = new TestController(video("current", null));
        controller.onPlaybackStopped();
        controller.onPlay();
        endIn(-1);
        controller.onControlsShown(true);

        assertEquals(0, ShadowToast.shownToastCount());
    }

    @Test
    public void lateSuggestionsAreRemovedPeriodically() {
        endIn(20);
        TestController controller = new TestController(video("current", null));

        controller.onControlsShown(true);
        assertEquals(1, controller.mRemoveLateCount);

        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        assertEquals(2, controller.mRemoveLateCount);

        controller.mIsOverlayShown = false;
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS);
        assertEquals("The controls are hidden", 2, controller.mRemoveLateCount);

        controller.mIsOverlayShown = true;
        controller.onControlsShown(true);
        controller.onEngineReleased();
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS);
        assertEquals(3, controller.mRemoveLateCount);
    }

    @Test
    public void nothingHappensWithoutEndTime() {
        TestController controller = new TestController(video("current", null));
        controller.onControlsShown(true);
        controller.onPlaybackStopped();

        assertEquals(0, controller.mRemoveLateCount);
    }

    @Test
    public void endTimeMessageIsShownWhenAllSuggestionsAreFilteredOut() throws Exception {
        endIn(20);
        TestController controller = new TestController(video("current", null));
        controller.onPlaybackStopped();
        assertEquals("No suggestions yet", 0, ShadowToast.shownToastCount());

        setField(controller, "mHasFilterableGroup", true);
        controller.mHasSuggestions = true;
        controller.onPlaybackStopped();
        assertEquals(0, ShadowToast.shownToastCount());

        controller.mHasSuggestions = false;
        Disposable nextPage = Disposables.empty();
        setField(controller, "mActions", Collections.singletonList(nextPage));
        controller.onPlaybackStopped();
        assertEquals("Still loading", 0, ShadowToast.shownToastCount());

        nextPage.dispose();
        controller.onPlaybackStopped();
        assertEquals(1, ShadowToast.shownToastCount());
        assertTrue(ShadowToast.getTextOfLatestToast().startsWith("No more matching videos"));
    }

    @Test
    public void endTimeMessageIsNotShownWhileThereIsNextVideoInQueue() throws Exception {
        endIn(20);
        Video current = video("current", null);
        Playlist.instance().add(current);
        Playlist.instance().add(video("next", null));
        Playlist.instance().setCurrent(current);
        TestController controller = new TestController(current);
        setField(controller, "mHasFilterableGroup", true);

        controller.onPlaybackStopped();

        assertEquals(0, ShadowToast.shownToastCount());
    }

    @Test
    public void suggestionsAreFilteredExceptThePlaylist() throws Exception {
        endIn(20);
        AtomicInteger requests = new AtomicInteger();
        TestController controller = new TestController(video("current", null));
        setPages(controller, Observable.defer(() -> {
            requests.incrementAndGet();
            return Observable.empty();
        }));

        appendSuggestions(controller, video("current", "PLxxxx"), createRow("a"), createRow("b"));
        controller.onPlaybackStopped();
        assertEquals("The playlist is complete", 2, controller.mSuggestions.get(0).getSize());
        assertEquals(1, controller.mSuggestions.get(1).getSize());
        assertEquals("The playlist is visible", 0, ShadowToast.shownToastCount());

        requests.set(0);
        appendSuggestions(controller, video("current", null), createRow("a"), createRow("b"));
        controller.onPlaybackStopped();
        assertEquals(1, controller.mSuggestions.get(0).getSize());
        assertEquals("a short", controller.mSuggestions.get(0).get(0).videoId);
        assertEquals(1, controller.mSuggestions.get(1).getSize());
        assertEquals("Both rows are continued", 2, requests.get());
        assertEquals(1, ShadowToast.shownToastCount());

        appendSuggestions(controller, video("current", null));
        controller.onPlaybackStopped();
        assertEquals("Nothing to filter", 1, ShadowToast.shownToastCount());
    }

    @Test
    public void numberOfFilteredPagesIsLimited() throws Exception {
        endIn(20);
        AtomicInteger pages = new AtomicInteger();
        TestController controller = new TestController(video("current", null));
        setPages(controller, Observable.fromCallable(() -> createPage("video" + pages.incrementAndGet())));
        VideoGroup group = createGroup(10);

        controller.onScrollEnd(group.get(0));

        assertEquals(3, pages.get());
        assertEquals(13, group.getSize());
    }

    @Test
    public void filteredRowIsLoadedAgainOnlyAfterThePreviousPage() throws Exception {
        endIn(20);
        AtomicInteger requests = new AtomicInteger();
        AtomicReference<Observable<MediaGroup>> response = new AtomicReference<>(Observable.error(new IllegalStateException()));
        TestController controller = new TestController(video("current", null));
        setPages(controller, Observable.defer(() -> {
            requests.incrementAndGet();
            return response.get();
        }));
        Video last = createGroup(1).get(0);

        controller.onScrollEnd(last);
        controller.onScrollEnd(last);
        assertEquals("Load error", 2, requests.get());

        response.set(Observable.never());
        controller.onScrollEnd(last);
        controller.onScrollEnd(last);
        assertEquals("Still loading", 3, requests.get());

        controller.onFinish();
        controller.onScrollEnd(last);
        assertEquals("Loading is canceled", 4, requests.get());
    }

    @Test
    public void nextSectionVideoIsSearchedOnMorePagesIfFiltered() throws Exception {
        assertEquals(1, countNextSectionVideoRequests());

        endIn(20);

        assertEquals(3, countNextSectionVideoRequests());
    }

    private static MediaGroup createRow(String title) {
        return fake(MediaGroup.class, "getType", MediaGroup.TYPE_SUGGESTIONS, "getTitle", title, "getMediaItems", Arrays.asList(
                fake(MediaItem.class, "getVideoId", title + " short", "getTitle", "short", "getDurationMs", 60_000L),
                fake(MediaItem.class, "getVideoId", title + " long", "getTitle", "long", "getDurationMs", 60 * 60_000L)));
    }

    private static void appendSuggestions(TestController controller, Video video, MediaGroup... rows) throws Exception {
        controller.mSuggestions.clear();
        Method method = SuggestionsController.class.getDeclaredMethod("appendSuggestions", Video.class, MediaItemMetadata.class);
        method.setAccessible(true);
        method.invoke(controller, video, fake(MediaItemMetadata.class, "getSuggestions", Arrays.asList(rows)));
    }

    private static int countNextSectionVideoRequests() throws Exception {
        List<PublishSubject<MediaGroup>> requests = new ArrayList<>();
        VideoGroup group = createGroup(1);
        TestController controller = new TestController(group.get(0));
        setPages(controller, Observable.defer(() -> {
            requests.add(PublishSubject.create());
            return requests.get(requests.size() - 1);
        }));

        Method method = SuggestionsController.class.getDeclaredMethod("findNextSectionVideo", Video.class);
        method.setAccessible(true);
        method.invoke(controller, group.get(0));

        for (int i = 0; i < requests.size() && i < 10; i++) { // each empty page may cause the next request
            requests.get(i).onNext(fake(MediaGroup.class, "getMediaItems", Collections.emptyList()));
        }

        return requests.size();
    }

    private static void setPages(SuggestionsController controller, Observable<MediaGroup> pages) throws Exception {
        setField(controller, "mContentService", fake(ContentService.class, "continueGroupObserve", pages));
        setField(controller, "mBrowseProcessor", new BrowseProcessorManager(controller.getContext(), item -> {}));
    }

    private static VideoGroup createGroup(int size) {
        VideoGroup group = VideoGroup.from(createPage("first0"));
        group.makeFilterable();

        for (int i = 1; i < size; i++) {
            VideoGroup.from(group, createPage("first" + i));
        }

        return group;
    }

    private static void setField(SuggestionsController controller, String name, Object value) throws Exception {
        Field field = SuggestionsController.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(controller, value);
    }

    private static MediaGroup createPage(String videoId) {
        MediaItem item = fake(MediaItem.class, "getVideoId", videoId, "getTitle", videoId, "getDurationMs", 60_000L);
        return fake(MediaGroup.class, "getType", MediaGroup.TYPE_SUGGESTIONS, "getMediaItems", Collections.singletonList(item));
    }

    private static void endIn(int minutes) {
        EndTimeData.instance(RuntimeEnvironment.application).setEndMinutes((int) (System.currentTimeMillis() / 60_000) + minutes);
    }

    private static Video video(String videoId, String playlistId) {
        Video video = new Video();
        video.videoId = videoId;
        video.playlistId = playlistId;
        return video;
    }

    private static class TestController extends SuggestionsController {
        private final PlaybackView mPlayer;
        private final Video mVideo;
        private boolean mHasSuggestions;
        private final List<VideoGroup> mSuggestions = new ArrayList<>();
        private boolean mIsOverlayShown = true;
        private int mRemoveLateCount;

        private TestController(Video video) {
            mPlayer = (PlaybackView) Proxy.newProxyInstance(
                    PlaybackView.class.getClassLoader(),
                    new Class<?>[]{PlaybackView.class},
                    (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "isOverlayShown":
                                return mIsOverlayShown;
                            case "updateSuggestions":
                                mSuggestions.add((VideoGroup) args[0]);
                                return null;
                            case "removeLateSuggestions":
                                mRemoveLateCount++;
                                return mHasSuggestions;
                            default:
                                return method.getReturnType() == boolean.class ? false : null;
                        }
                    });
            mVideo = video;
        }

        @Override
        public Context getContext() {
            return RuntimeEnvironment.application;
        }

        @Override
        public PlaybackView getPlayer() {
            return mPlayer;
        }

        @Override
        public Video getVideo() {
            return mVideo;
        }
    }
}
