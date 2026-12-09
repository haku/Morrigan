package morrigan.player;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import morrigan.engines.playback.IPlaybackEngine;
import morrigan.engines.playback.IPlaybackEngine.PlayState;
import morrigan.engines.playback.IPlaybackStatusListener;
import morrigan.engines.playback.PlaybackEngineFactory;
import morrigan.engines.playback.PlaybackException;
import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.MediaFactory;
import morrigan.transcode.TranscodeContext;

public class LocalPlayer extends AbstractPlayer implements Player {

	private static final Logger LOG = LoggerFactory.getLogger(LocalPlayer.class);

	private final PlaybackEngineFactory playbackEngineFactory;
	private final AtomicLong playbackStartTimeMillis = new AtomicLong();

	public LocalPlayer(
			final String id,
			final String name,
			final PlayerRegister register,
			final MediaFactory mediaFactory,
			final PlaybackEngineFactory playbackEngineFactory,
			final ScheduledExecutorService schEx,
			final PlayerStateStorage playerStateStorage,
			final TranscodeContext transcodeContext) {
		super(id, name, register, mediaFactory, schEx, playerStateStorage, transcodeContext);
		this.playbackEngineFactory = playbackEngineFactory;
	}

	@Override
	protected void onDispose () {
		setCurrentItem(null);
		finalisePlaybackEngine();
	}

//	- - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - -
//	Playback engine.

	IPlaybackEngine playbackEngine = null;

	@Override
	public boolean isPlaybackEngineReady () {
		return (this.playbackEngine != null);
	}

	private synchronized IPlaybackEngine getPlaybackEngine (final boolean create) {
		if (this.playbackEngine == null && create) {
			this.playbackEngine = this.playbackEngineFactory.newPlaybackEngine();
			if (this.playbackEngine == null) throw new RuntimeException("Failed to create playback engine instance.");
			this.playbackEngine.setStatusListener(this.playbackStatusListener);
		}

		return this.playbackEngine;
	}

	private void finalisePlaybackEngine () {
		IPlaybackEngine eng = null;

		eng = getPlaybackEngine(false);

		if (eng!=null) {
			try {
				eng.stopPlaying();
			}
			catch (final PlaybackException e) {
				LOG.error("{}: Failed top stop playback.", getId(), e);
			}
			eng.unloadFile();
			eng.finalise();
		}

		if (this.playbackEngineFactory != null) {
			this.playbackEngineFactory.dispose();
		}
	}

//	- - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - -
//	Playback management.

	long _currentPositionSeconds = -1; // In seconds.
	int _currentTrackDurationSeconds = -1; // In seconds.

	@Override
	protected void loadAndPlay (final PlayItem item, final long playFromPositionMillis, final boolean startPaused) throws MorriganException {
		final String mediaLocation;
		if (item.hasAltFile()) {
			mediaLocation = item.getAltFile().getAbsolutePath();
			if (!Files.isReadable(Paths.get(mediaLocation))) throw new MorriganException("Alt file not found for item " + item + ": " + mediaLocation);
		}
		else if (item.getItem().hasRemoteLocation()) {
			if (item.hasList()) {
				mediaLocation = item.getList().prepairRemoteLocation(item.getItem(), this.transcodeContext.contentProxy);
			}
			else {
				mediaLocation = item.getItem().getRemoteLocation();
			}
		}
		else {
			mediaLocation = item.getItem().getFilepath();
			if (!Files.isReadable(Paths.get(mediaLocation))) throw new MorriganException("File not found for item " + item + ": " + mediaLocation);
		}

		final IPlaybackEngine engine = getPlaybackEngine(true);
		synchronized (engine) {
			LOG.debug("{}: Loading: {}", getId(), item.getItem().getTitle());
			final PlayItem prevItem = setCurrentItem(item);
			if (prevItem != null) recordPlaybackOver(prevItem, false);

			engine.setFile(mediaLocation);
			engine.loadTrack();
			if (playFromPositionMillis > 0L) {
				engine.setPositionMillis(playFromPositionMillis);
				this._currentPositionSeconds = playFromPositionMillis / 1000L;  // ensure this is set so that if listener does not trigger it gets saved again.
			}
			if (!startPaused) engine.startPlaying();

			this._currentTrackDurationSeconds = engine.getDuration();
			LOG.debug("{}: Started to play: {}", getId(), item.getItem().getTitle());

			this.playbackStartTimeMillis.set(System.currentTimeMillis());
			if (playFromPositionMillis <= 0L) this.playbackRecorder.recordStarted(item);
			this.schEx.submit(() -> saveState());
		} // END synchronized.
	}

	/**
	 * For UI handlers to call.
	 */
	@Override
	public void pausePlaying () {
		try {
			internal_pausePlaying();
		} catch (final MorriganException e) {
			getListeners().onException(e);
		}
	}

	/**
	 * For UI handlers to call.
	 */
	@Override
	public void stopPlaying () {
		try {
			internal_stopPlaying();
		} catch (final MorriganException e) {
			getListeners().onException(e);
		}
	}

	@Override
	public PlayState getEnginePlayState () {
		final IPlaybackEngine eng = getPlaybackEngine(false);
		if (eng!=null) {
			return eng.getPlaybackState();
		}
		return PlayState.STOPPED;
	}

	@Override
	public long getCurrentPositionSeconds () {
		return this._currentPositionSeconds;
	}

	@Override
	public int getCurrentTrackDurationFromRendererSeconds () {
		return this._currentTrackDurationSeconds;
	}

	@Override
	public void seekTo (final double d) {
		try {
			internal_seekTo(d);
		} catch (final MorriganException e) {
			getListeners().onException(e);
		}
	}

	@Override
	public void setPositionMillis(final long millis) {
		final IPlaybackEngine eng = getPlaybackEngine(false);
		if (eng == null) return;

		synchronized (eng) {
			eng.setPositionMillis(millis);
			getListeners().afterSeek();
		}
	}

	private void internal_pausePlaying () throws MorriganException {
		final IPlaybackEngine eng = getPlaybackEngine(true);
		synchronized (eng) {
			final PlayState playbackState = eng.getPlaybackState();
			if (playbackState == PlayState.PAUSED) {
				eng.resumePlaying();
			}
			else if (playbackState == PlayState.PLAYING) {
				eng.pausePlaying();
			}
			else if (playbackState == PlayState.STOPPED) {
				final PlayItem ci = getCurrentItem();
				if (ci != null) loadAndStartPlaying(ci, 0L, false);
			}
			else {
				getListeners().onException(new PlaybackException("Don't know what to do.  Playstate=" + playbackState + "."));
			}
		} // END synchronized.
	}

	/**
	 * For internal use.  Does not update GUI.
	 * @throws ImplException
	 * @throws PlaybackException
	 */
	private void internal_stopPlaying () throws PlaybackException {
		/* Don't go and make a player engine instance
		 * just to call stop on it.
		 */
		final IPlaybackEngine eng = getPlaybackEngine(false);
		if (eng != null) {
			synchronized (eng) {
				eng.stopPlaying();
				eng.unloadFile();
			}
		}
	}

	@Deprecated
	protected void internal_seekTo (final double d) throws MorriganException {
		final IPlaybackEngine eng = getPlaybackEngine(false);
		if (eng!=null) {
			synchronized (eng) {
				eng.seekTo(d);
				getListeners().afterSeek();
			}
		}
	}

	private void recordPlaybackOver(final PlayItem item, final boolean completed) {
		final long startTimeMillis = this.playbackStartTimeMillis.getAndSet(0L);
		if (startTimeMillis <= 0L) return;
		this.playbackRecorder.recordCompleted(item, completed, startTimeMillis);
	}

	@Override
	public Integer getVolume() {
		final IPlaybackEngine eng = getPlaybackEngine(false);
		if (eng == null) return null;
		final int volume = eng.getVolume();
		if (volume == -1) return null;
		return volume;
	}

	@Override
	public Integer getVolumeMaxValue() {
		final IPlaybackEngine eng = getPlaybackEngine(false);
		if (eng == null) return null;
		return eng.getVolumeMaxValue();
	}

	@Override
	public void setVolume(final int newVolume) {
		final IPlaybackEngine eng = getPlaybackEngine(false);
		if (eng == null) return;
		eng.setVolume(newVolume);
	}

	private final IPlaybackStatusListener playbackStatusListener = new IPlaybackStatusListener () {

		@Override
		public void positionChanged(final long positionSeconds) {
			LocalPlayer.this._currentPositionSeconds = positionSeconds;
			getListeners().positionChanged(positionSeconds, getCurrentTrackDurationSeconds());
		}

		@Override
		public void durationChanged(final int durationSeconds) {
			LocalPlayer.this._currentTrackDurationSeconds = durationSeconds;

			if (durationSeconds > 0) {
				final PlayItem c = getCurrentItem();
				if (c != null && c.hasListAndItem()) {
					if (c.getItem().getDuration() != durationSeconds) {
						try {
							LOG.debug("{}: setting item duration={}.", getId(), durationSeconds);
							c.getList().setTrackDuration(c.getItem(), durationSeconds);
						}
						catch (final MorriganException e) {
							LOG.error("{}: Failed to update track duration.", getId(), e);
						}
					}
				}
			}

			getListeners().positionChanged(getCurrentPositionSeconds(), durationSeconds);
		}

		@Override
		public void statusChanged(final PlayState state, final boolean isEndOfTrack) {
			if (isEndOfTrack) {
				LOG.debug("{}: Player received endOfTrack event.", getId());
				recordPlaybackOver(getCurrentItem(), isEndOfTrack);

				// Play next track?
				try {
					final PlayItem nextItemToPlay = findNextItemToPlay();
					if (nextItemToPlay != null) {
						loadAndStartPlaying(nextItemToPlay, 0L, false);
					}
					else {
						LOG.info("{}: No more tracks to play.", getId());
						getListeners().currentItemChanged(null);
					}
				}
				catch (final MorriganException e) {
					getListeners().onException(e);
				}
			}

			getListeners().playStateChanged(state, null);
		}

		@Override
		public void onError(final Exception e) {
			getListeners().onException(e);
		}

	};

}