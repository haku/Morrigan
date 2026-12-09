package morrigan.server.boot;

import java.util.concurrent.atomic.AtomicReference;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import morrigan.engines.playback.IPlaybackEngine.PlayState;
import morrigan.player.PlayItem;
import morrigan.player.PlaybackOrder;
import morrigan.player.Player;
import morrigan.player.Player.PlayerEventListener;
import morrigan.transcode.Transcode;

class ServerPlayerEventHandler implements PlayerEventListener {

	private static final Logger LOG = LoggerFactory.getLogger(ServerPlayerEventHandler.class);

	private final ServerPlayerContainer playerContainer;
	private final AtomicReference<PlayState> prevPlayState = new AtomicReference<>();

	public ServerPlayerEventHandler (final ServerPlayerContainer playerContainer) {
		if (playerContainer == null) throw new IllegalArgumentException();
		this.playerContainer = playerContainer;
	}

	public synchronized void dispose() {
	}

	public Player getPlayer () {
		return this.playerContainer.getPlayer();
	}

	private void outputStatus (final PlayState playState, final PlayItem item) {
		final Player player = this.playerContainer.getPlayer();

		String playerName = "";
		if (player != null) playerName = player.getId();

		PlayState ps = playState;
		if (ps == null && player != null) ps = player.getPlayState();

		PlayItem i = item;
		if (i == null && player != null) i = player.getCurrentItem();

		final PlayState oldPs = this.prevPlayState.getAndSet(ps);
		if (ps != oldPs) {
			String msg = playerName + ": ";
			if (ps != null) msg += ps;
			if (i != null) {
				msg += " " + i.getTitle();
			}

			LOG.info(msg);
		}
	}

//	- - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - -

	@Override
	public void playOrderChanged (final PlaybackOrder newPlaybackOrder) {
		// unused.
	}

	@Override
	public void transcodeChanged (final Transcode newTranscode) {
		// unused.
	}

	@Override
	public void currentItemChanged (final PlayItem newItem) {
		outputStatus(null, newItem);
	}

	@Override
	public void playStateChanged (final PlayState newPlayState, final PlayItem newItem) {
		outputStatus(newPlayState, newItem);
	}

	@Override
	public void positionChanged (final long newPositionSeconds, final int durationSeconds) {
		// unused.
	}

	@Override
	public void afterSeek() {
		// unused.
	}

//	- - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - -

	@Override
	public void onException (final Exception e) {
		// TODO propagate to the UI!
		LOG.warn("asyncThrowable", e);
	}

}
