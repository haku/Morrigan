package morrigan.player;

import java.io.File;
import java.io.FileNotFoundException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import morrigan.engines.playback.IPlaybackEngine.PlayState;
import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.MediaFactory;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaList;
import morrigan.model.media.MediaListChangeListener;
import morrigan.transcode.Transcode;
import morrigan.transcode.TranscodeContext;
import morrigan.transcode.TranscodeProfile;
import morrigan.transcode.Transcoder;
import morrigan.util.ExponentialBackoff;
import morrigan.util.StringHelper;

public abstract class AbstractPlayer implements Player {

	private static final long SAVE_STATE_INTERVAL_MINUTES = 5;
	private static final Logger LOG = LoggerFactory.getLogger(AbstractPlayer.class);

	protected final ScheduledExecutorService schEx;
	protected final PlaybackRecorder playbackRecorder;

	private final String id;
	private final String name;
	private final PlayerRegister register;
	private final MediaFactory mediaFactory;
	private final PlayerStateStorage playerStateStorage;

	private final AtomicBoolean alive = new AtomicBoolean(true);
	private final List<Runnable> onDisposeListener = new ArrayList<>();

	private final PlayerQueue queue = new DefaultPlayerQueue();
	private final PlayerEventListenerCaller listeners = new PlayerEventListenerCaller();

	private final AtomicReference<PlaybackOrder> playbackOrder = new AtomicReference<>(PlaybackOrder.MANUAL);
	/**
	 * What was actually used if the list does not support the requested order.
	 */
	private volatile PlaybackOrder playbackOrderOverride = null;

	private final AtomicReference<MediaList> currentList = new AtomicReference<>();
	private final AtomicReference<PlayItem> currentItem = new AtomicReference<>();
	private final AtomicInteger currentItemDurationSeconds = new AtomicInteger(-1);

	private final AtomicReference<Transcode> transcode = new AtomicReference<>(Transcode.NONE);
	protected final TranscodeContext transcodeContext;
	private final Transcoder transcoder;

	private final ScheduledFuture<?> saveStatePeriodicFuture;
	private volatile long saveStatePeriodicQueueVersion;
	private volatile PlayState saveStatePeriodicPlayState;

	private final ExponentialBackoff stateRestoreBackoff = new ExponentialBackoff(Duration.ofSeconds(30), Duration.ofMinutes(10));
	private volatile boolean stateRestoreAttempted = false;
	private volatile boolean loadingTrack = false;

	public AbstractPlayer(
			final String id,
			final String name,
			final PlayerRegister register,
			final MediaFactory mediaFactory,
			final ScheduledExecutorService schEx,
			final PlayerStateStorage playerStateStorage,
			final TranscodeContext transcodeContext) {
		this.id = id;
		this.name = name;
		this.register = register;
		this.mediaFactory = mediaFactory;
		this.schEx = schEx;
		this.playerStateStorage = playerStateStorage;
		this.transcodeContext = transcodeContext;
		this.playbackRecorder = new PlaybackRecorder(schEx);
		this.transcoder = new Transcoder(id);
		this.saveStatePeriodicFuture = this.schEx.scheduleWithFixedDelay(this::saveStatePeriodic, SAVE_STATE_INTERVAL_MINUTES,
				SAVE_STATE_INTERVAL_MINUTES, TimeUnit.MINUTES);
	}

	@Override
	public final void dispose () {
		if (this.alive.compareAndSet(true, false)) {
			try {
				this.saveStatePeriodicFuture.cancel(false);
				this.register.unregister(this);
			}
			finally {
				try {
					for (final Runnable runnable : this.onDisposeListener) {
						runnable.run();
					}
				}
				finally {
					saveState();
					this.transcoder.dispose();
					onDispose();
				}
			}
		}
	}

	/**
	 * Will be called only once.
	 */
	protected abstract void onDispose ();

	@Override
	public boolean isDisposed () {
		return !this.alive.get();
	}

	@Override
	public void addOnDisposeListener(final Runnable runnable) {
		this.onDisposeListener.add(runnable);
	}

	protected void checkAlive () {
		if (!this.alive.get()) throw new IllegalStateException("Player is disposed: " + toString());
	}

	/**
	 * This is a separate call in case the saved state is broken in some way, so can be used to signal giving up.
	 */
	@Override
	public void markStateRestoreAttempted() {
		this.stateRestoreAttempted = true;
	}

	// TODO save playFromPositionMillis and startPaused somewhere so they get saved back out to protect against
	// successive restarts where resolving the item fails.

	@Override
	public void scheduleRestore(final PlayItem argItem, final long playFromPositionMillis, final boolean startPaused) {
		if (argItem == null) return;

		final PlayItem curItem = getCurrentItem();
		if (!argItem.equals(curItem)) {
			LOG.info("{}: Abandoning restore as item does not match current ({} != {}).", this.id, argItem, curItem);
			return;
		}

		try {
			final PlayItem readyItem = argItem.makeReady(this.mediaFactory);

			if (readyItem != null) {
				loadAndStartPlaying(readyItem, playFromPositionMillis, startPaused);
				LOG.info("{}: Scheduled restore successful.");
				return;
			}

			final Duration delay = this.stateRestoreBackoff.getDelay();
			LOG.info("{}: Can not make play item ready, retry in: {}", this.id, delay);

			this.schEx.schedule(
					() -> scheduleRestore(argItem, playFromPositionMillis, startPaused),
					delay.toMillis(), TimeUnit.MILLISECONDS);
		}
		catch (final Exception e) {
			this.listeners.onException(e);
		}

	}

	/**
	 * A hint. May be handled asynchronously.
	 */
	protected void saveState() {
		try {
			if (this.stateRestoreAttempted) {
				this.playerStateStorage.writeState(this);
			}
			else {
				LOG.info("{}: Not saving player state as a restore has not yet been attempted.", this.id);
			}
		}
		catch (final Exception e) {
			this.listeners.onException(e);
		}
	}

	private void saveStatePeriodic() {
		if (!this.alive.get()) return;
		final PlayState playState = getPlayState();
		final long queueVersion = this.queue.getVersion();
		if (this.saveStatePeriodicPlayState != playState || this.saveStatePeriodicQueueVersion != queueVersion) {
			saveState();
			this.saveStatePeriodicPlayState = playState;
			this.saveStatePeriodicQueueVersion = queueVersion;
		}
	}

	public PlayerEventListener getListeners () {
		return this.listeners;
	}

	@Override
	public String getId () {
		return this.id;
	}

	@Override
	public String getName () {
		return this.name;
	}

	@Override
	public String toString () {
		return new StringBuilder(getClass().getSimpleName()).append("{")
				.append("id=").append(getId())
				.append(" name=").append(getName())
				.append(" order=").append(getPlaybackOrder())
				.append("}").toString();
	}

	@Override
	public void addEventListener (final PlayerEventListener listener) {
		this.listeners.addEventListener(listener);
	}

	@Override
	public void removeEventListener (final PlayerEventListener listener) {
		this.listeners.removeEventListener(listener);
	}

	@Override
	public void setCurrentList(final MediaList list) {
		this.currentList.set(list);
	}

	@Override
	public MediaList getCurrentList() {
		MediaList list = this.currentList.get();
		if (list != null) return list;

		final PlayItem item = getCurrentItem();
		list = item == null || !item.isReady() ? null : item.getList();
		if (list != null) this.currentList.compareAndExchange(null, list);

		return this.currentList.get();
	}

	@Override
	public PlayItem setCurrentItem(final PlayItem item) {
		final PlayItem old = this.currentItem.getAndSet(item);
		if (!Objects.equals(old, item)) {
			this.currentItemDurationSeconds.set(-1);
			if (old != null && old.isReady() && old.hasList()) old.getList().removeChangeEventListener(this.listChangeListener);
		}
		if (item != null && item.isReady() && item.hasList()) item.getList().addChangeEventListener(this.listChangeListener);
		getListeners().currentItemChanged(item);
		return old;
	}

	@Override
	public PlayItem getCurrentItem() {
		return this.currentItem.get();
	}

	@Override
	public int getCurrentTrackDurationAsMeasured() {
		return this.currentItemDurationSeconds.get();
	}

	protected void setCurrentTrackDurationAsMeasured(final int newDuration) {
		this.currentItemDurationSeconds.set(newDuration);
	}

	@Override
	public final int getCurrentTrackDurationSeconds () {
		final int asMeasured = getCurrentTrackDurationAsMeasured();
		if (asMeasured > 0) return asMeasured;

		final PlayItem item = getCurrentItem();
		if (item != null && item.isReady() && item.hasItem()) {
			final int itemDuration = item.getItem().getDuration();
			if (itemDuration > 0) return itemDuration;
		}

		return getCurrentTrackDurationFromRendererSeconds();
	}

	private final MediaListChangeListener listChangeListener = new MediaListChangeListener.Blank() {
		@Override
		public void mediaItemsUpdated(final MediaItem... items) {
			final PlayItem playItem = getCurrentItem();
			if (playItem == null || !playItem.isReady() || !playItem.hasItem()) return;

			for (final MediaItem item : items) {
				if (playItem.getItem().sameItemAs(item)) AbstractPlayer.this.listeners.currentItemChanged(playItem);
			}
		}
	};

	@Override
	public PlayerQueue getQueue () {
		return this.queue;
	}

	@Override
	public void setPlaybackOrder (final PlaybackOrder order) {
		if (order == null) throw new IllegalArgumentException("Order can not be null.");
		final PlaybackOrder old = this.playbackOrder.getAndSet(order);
		this.listeners.playOrderChanged(order);
		if (order != old) saveState();
	}

	@Override
	public PlaybackOrder getPlaybackOrder () {
		return this.playbackOrder.get();
	}

	@Override
	public PlaybackOrder getPlaybackOrderOverride() {
		return this.playbackOrderOverride;
	}

	@Override
	public void setTranscode (final Transcode transcode) {
		if (transcode == null) throw new IllegalArgumentException("Transcode can not be null.");
		final Transcode old = this.transcode.getAndSet(transcode);
		this.listeners.transcodeChanged(transcode);
		if (transcode != old) saveState();
	}

	@Override
	public Transcode getTranscode () {
		return this.transcode.get();
	}

	@Override
	public final void loadAndStartPlaying (final MediaList list) {
		loadAndStartPlaying(list, null, 0);
	}

	@Override
	public final void loadAndStartPlaying (final MediaList list, final MediaItem track, final long playFromPositionMillis) {
		loadAndStartPlaying(PlayItem.makeReady(list, track), playFromPositionMillis, false);
	}

	@Override
	public final void loadAndStartPlaying (final PlayItem item, final long playFromPositionMillis, final boolean startPaused) {
		checkAlive();
		if (item == null) throw new IllegalArgumentException("PlayItem can not be null.");

		if (item.getType().isPseudo()) {
			switch (item.getType()) {
				case STOP:
				case BLOCK:
					stopPlaying();
					return;
				default:
					throw new IllegalArgumentException("Do not know how to handle meta type: " + item.getType());
			}
		}

		loadAndStartPlayingTrack(item, playFromPositionMillis, startPaused);
	}

	@Override
	public final PlayState getPlayState () {
		if (this.loadingTrack) return PlayState.LOADING;
		return getEnginePlayState();
	}

	public abstract PlayState getEnginePlayState ();

	private void markLoadingState (final boolean isLoading, final PlayItem newItem) {
		this.loadingTrack = isLoading;
		if (newItem != null) getListeners().playStateChanged(getPlayState(), newItem);
	}

	private final Future<?> loadAndStartPlayingTrack (final PlayItem argItem, final long playFromPositionMillis, final boolean startPaused) {
		if (argItem == null) throw new IllegalArgumentException("PlayItem can not be null.");

		return this.schEx.submit(new Runnable() {
			@Override
			public void run () {
				markLoadingState(true, argItem);
				try {
					PlayItem item = argItem.makeReady(AbstractPlayer.this.mediaFactory);
					if (item == null) throw new MorriganException("Failed to resolve item: " + argItem);

					if (!item.hasItem()) {
						if (!item.hasList()) {
							LOG.info("{}: PlayItem has no item or list, so nothing to play: {}", AbstractPlayer.this.id, item);
							return;
						}
						AbstractPlayer.this.currentList.set(item.getList());  // list only items update the current list.

						final MediaItem track = findTrackForListOnlyPlayItem(item);
						if (track == null) {
							LOG.info("{}: No tracks found in list: {}", AbstractPlayer.this.id, item);
							return;
						}
						item = item.withItem(track);
					}

					if (StringHelper.notBlank(item.getItem().getFilepath())) {
						final File file = new File(item.getItem().getFilepath());
						if (!file.exists()) throw new FileNotFoundException(file.getAbsolutePath());
					}
					else if (!item.getItem().hasRemoteLocation()) {
						throw new FileNotFoundException("Track has no filepath or remote location: " + item.getItem());
					}

					AbstractPlayer.this.listeners.currentItemChanged(item);

					final TranscodeProfile tProfile = getTranscode().profileForItem(AbstractPlayer.this.transcodeContext, item.getList(), item.getItem());
					if (tProfile != null) {
						AbstractPlayer.this.transcoder.transcodeToFile(tProfile);
						final File altFile = tProfile.getCacheFileEvenIfItDoesNotExist();  // This should exist because the transcode just ran.
						item = item.withAltFile(altFile);
					}

					loadAndPlay(item, playFromPositionMillis, startPaused);
				}
				catch (final Exception e) { // NOSONAR reporting exceptions.
					rollbackToTopOfQueue(argItem);
					AbstractPlayer.this.listeners.onException(e);
				}
				finally {
					markLoadingState(false, null);
				}
			}
		});
	}

	private void rollbackToTopOfQueue (final PlayItem item) {
		if (item.equals(getCurrentItem())) return;
		this.queue.addToQueueTop(item.withoutId());
	}

	@Override
	public void nextTrack () {
		checkAlive();
		try {
			final PlayItem nextItemToPlay = findNextItemToPlay();
			if (nextItemToPlay != null) {
				loadAndStartPlaying(nextItemToPlay, 0L, false);
			}
			else {
				LOG.info("{}: findNextItemToPlay() => null", AbstractPlayer.this.id);
				stopPlaying();
			}
		}
		catch (final MorriganException e) {
			getListeners().onException(e);
		}
	}

	private MediaItem findTrackForListOnlyPlayItem(final PlayItem pi) {
		PlaybackOrder order = getPlaybackOrder();
		if (order == PlaybackOrder.MANUAL && pi.hasId()) {
			// For a queue item we need to find a track, even if in MANUAL mode.
			// And since there is no UI to specify anything else, default to RANDOM.
			order = PlaybackOrder.RANDOM;
		}
		try {
			return callChooseItemOnList(pi.getList(), order, null);
		}
		catch (final MorriganException e) {
			this.listeners.onException(e);
			return null;
		}
	}

	/**
	 * Clients must not call this method.
	 * Already synchronised.
	 * PlayItem has been validated.
	 */
	protected abstract void loadAndPlay (final PlayItem item, final long playFromPositionMillis, final boolean startPaused) throws Exception;

	protected PlayItem findNextItemToPlay () throws MorriganException {
		final PlayItem queueItem = this.queue.takeFromQueue();
		if (queueItem != null) return queueItem;

		final PlayItem current = getCurrentItem();
		final MediaList curList = getCurrentList();
		final PlaybackOrder pbOrder = getPlaybackOrder();

		if (current != null && current.hasListAndItem() && current.getList().equals(curList)) {
			final MediaItem nextTrack = callChooseItemOnList(current.getList(), pbOrder, current.getItem());
			if (nextTrack != null) {
				return PlayItem.makeReady(current.getList(), nextTrack);
			}
		}

		final MediaItem nextTrack = callChooseItemOnList(curList, pbOrder, null);
		if (nextTrack != null) {
			return PlayItem.makeReady(curList, nextTrack);
		}

		return null;
	}

	private MediaItem callChooseItemOnList(final MediaList list, final PlaybackOrder order, final MediaItem item) throws MorriganException {
		if (list == null) return null;
		if (order == PlaybackOrder.MANUAL) return null;  // do this here so list impls do not have to.

		final PlaybackOrder orderToUse = list.getSupportedChooseMethods().contains(order) ? order : list.getDefaultChooseMethod();
		this.playbackOrderOverride = orderToUse != order ? orderToUse : null;

		final long start = System.nanoTime();
		final MediaItem ret = list.chooseItem(orderToUse, item);
		final long duration = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
		LOG.info("{}: list {} choose using {} ({}ms): {}", this.id, list, orderToUse, duration, ret);

		return ret;
	}

}
