package morrigan.dlna.players;

import java.util.concurrent.atomic.AtomicBoolean;

import morrigan.dlna.players.DlnaPlayingParamsFactory.DlnaPlayingParams;
import morrigan.player.PlayItem;
import morrigan.player.PlaybackRecorder;
import morrigan.util.StringHelper;

class DlnaToPlay {

	private final PlayItem item;
	private final DlnaPlayingParams playingParams;
	private final PlaybackRecorder playbackRecorder;
	private final boolean doNotRecordStart;

	public DlnaToPlay (final PlayItem item, final DlnaPlayingParams playingParams, final PlaybackRecorder playbackRecorder, final boolean doNotRecordStart) {
		if (item == null) throw new IllegalArgumentException();
		if (StringHelper.blank(playingParams.id)) throw new IllegalArgumentException();
		if (StringHelper.blank(playingParams.uri)) throw new IllegalArgumentException();
		if (playingParams.mimeType == null) throw new IllegalArgumentException();
		if (playingParams.durationSeconds < 1) throw new IllegalArgumentException("Can not play tracks without a known duration.");

		this.item = item;
		this.playingParams = playingParams;
		this.playbackRecorder = playbackRecorder;
		this.doNotRecordStart = doNotRecordStart;
	}

	public DlnaPlayingParams getPlayingParams() {
		return this.playingParams;
	}

	public String getId () {
		return this.playingParams.id;
	}

	public String getUri () {
		return this.playingParams.uri;
	}

	/**
	 * Will always be more than zero.
	 */
	public int getDurationSeconds () {
		return this.playingParams.durationSeconds;
	}

	@Override
	public String toString () {
		return String.format("toPlay{%s, %s}", this.playingParams.id, this.playingParams.uri);
	}

	private final AtomicBoolean trackStarted = new AtomicBoolean(false);
	private final AtomicBoolean trackEnded = new AtomicBoolean(false);
	private volatile long startTimeMillis = 0L;

	public void recordStartOfTrack() {
		if (this.trackStarted.compareAndSet(false, true)) {
			this.startTimeMillis = System.currentTimeMillis();

			// used when restoring player state.  in such a case startTimeMillis will be wrong but best we can do here.
			if (!this.doNotRecordStart) this.playbackRecorder.recordStarted(this.item);
		}
	}

	public void recordEndOfTrack(final boolean completed) {
		if (!this.trackStarted.get()) return;

		if (this.trackEnded.compareAndSet(false, true)) {
			this.playbackRecorder.recordCompleted(this.item, completed, this.startTimeMillis);
		}
	}

}
