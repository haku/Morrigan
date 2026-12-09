package morrigan.dlna.players;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.jupnp.controlpoint.ControlPoint;
import org.jupnp.model.meta.RemoteService;
import org.jupnp.support.model.TransportInfo;
import org.jupnp.support.model.TransportStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import morrigan.dlna.DlnaException;
import morrigan.dlna.UpnpHelper;
import morrigan.dlna.players.DlnaPlayingParamsFactory.DlnaPlayingParams;
import morrigan.engines.playback.IPlaybackEngine.PlayState;
import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.MediaFactory;
import morrigan.player.AbstractPlayer;
import morrigan.player.PlayItem;
import morrigan.player.PlayerRegister;
import morrigan.player.PlayerStateStorage;
import morrigan.transcode.TranscodeContext;

public abstract class AbstractDlnaPlayer extends AbstractPlayer {

	private static final Logger LOG = LoggerFactory.getLogger(AbstractDlnaPlayer.class);

	protected final ControlPoint controlPoint;
	protected final RemoteService avTransportSvc;

	protected final AvTransportActions avTransport;
	protected final RenderingControlActions renderingControl;
	private final DlnaPlayingParamsFactory dlnaPlayingParamsFactory;

	private final String uid;

	protected final PlayerEventCache playerEventCache = new PlayerEventCache();

	private final AtomicReference<DlnaPlayingParams> currentPlayingParams = new AtomicReference<>();

	private volatile PlayerState restorePositionState;

	public AbstractDlnaPlayer (
			final PlayerRegister register,
			final ControlPoint controlPoint,
			final RemoteService avTransportSvc,
			final DlnaPlayingParamsFactory dlnaPlayingParamsFactory,
			final ScheduledExecutorService schEx,
			final PlayerStateStorage playerStateStorage,
			final MediaFactory mediaFactory,
			final TranscodeContext transcodeContext,
			final AvTransportActions avTransportActions,
			final RenderingControlActions renderingControlActions) {
		super(UpnpHelper.idFromRemoteService(avTransportSvc), avTransportSvc.getDevice().getDetails().getFriendlyName(), register, mediaFactory,
				schEx, playerStateStorage, transcodeContext);
		this.controlPoint = controlPoint;
		this.avTransportSvc = avTransportSvc;

		if (avTransportActions != null) {
			this.avTransport = avTransportActions;
		}
		else {
			this.avTransport = new AvTransportActions(controlPoint, avTransportSvc);
		}

		if (renderingControlActions != null) {
			this.renderingControl = renderingControlActions;
		}
		else {
			final RemoteService renderingControlSvc = UpnpHelper.findFirstServiceOfType(avTransportSvc.getDevice(), UpnpHelper.SERVICE_RENDERINGCONTROL);
			if (renderingControlSvc != null) {
				this.renderingControl = new RenderingControlActions(controlPoint, renderingControlSvc);
			}
			else {
				this.renderingControl = null;
			}
		}

		this.dlnaPlayingParamsFactory = dlnaPlayingParamsFactory;
		this.uid = UpnpHelper.remoteServiceUid(avTransportSvc);
		addEventListener(this.playerEventCache);
	}

	public String getUid () {
		return this.uid;
	}

	public RemoteService getRemoteService() {
		return this.avTransportSvc;
	}

	@Override
	protected void onDispose () {
		LOG.info("Disposed {}: {}.", this.uid, toString());
	}

	@Override
	public boolean isPlaybackEngineReady () {
		return !isDisposed();
	}

	public void setCurrentPlayingParams(final DlnaPlayingParams playingParams) {
		this.currentPlayingParams.set(playingParams);
	}

	public DlnaPlayingParams getCurrentPlayingParams() {
		return this.currentPlayingParams.get();
	}

	@Override
	public long getCurrentPositionSeconds () {
		return this.playerEventCache.getPositionSeconds();
	}

	@Override
	public int getCurrentTrackDurationFromRendererSeconds() {
		return this.playerEventCache.getDurationSeconds();
	}

	@Override
	protected void loadAndPlay (final PlayItem item, final long playFromPositionMillis, final boolean startPaused) throws DlnaException, IOException, MorriganException {
		final DlnaPlayingParams playingParams = this.dlnaPlayingParamsFactory.make(item);

		long actualPlayFromMillis = playFromPositionMillis;
		if (actualPlayFromMillis <= 0L) {
			// Only restore position if for same item.
			final PlayerState rps = getRestorePositionState();
			final PlayItem cItem = rps != null ? rps.getCurrentItem() : null;
			if (cItem != null && cItem.isReady() && cItem.hasItem()) {
				if (Objects.equals(item.getItem(), cItem.getItem())) {
					actualPlayFromMillis = TimeUnit.SECONDS.toMillis(rps.getPositionSeconds());
					LOG.info("{}: Scheduled restore position: {}s", getId(), rps.getPositionSeconds());
				}
				else {
					LOG.info("{}: Not restoring position for {} as track is {}.",
							getId(), cItem.getItem(), item.getItem());
				}
			}
			clearRestorePositionState();
		}

		dlnaPlay(item, playingParams, actualPlayFromMillis, startPaused);

		// After dlnaPlay() because it will (likely) call setCurrentItem().
		setCurrentTrackDurationAsMeasured(playingParams.durationSeconds);
	}

	protected abstract void dlnaPlay (PlayItem item, DlnaPlayingParams playingParams, final long playFromPositionMillis, boolean startPaused) throws DlnaException;

	protected abstract boolean shouldBePlaying ();

	public PlayerState backupState () {
		return new PlayerState(getPlaybackOrder(), getTranscode(), getCurrentItem(), getCurrentPositionSeconds(), shouldBePlaying(), getQueue());
	}

	void restoreBackedUpState (final PlayerState state) {
		if (state == null) return;
		setPlaybackOrder(state.getPlaybackOrder());
		setTranscode(state.getTranscode());
		setCurrentItem(state.getCurrentItem());
		this.restorePositionState = state;
		state.addItemsToQueue(getQueue());

		if (state.isPlaying() && state.getCurrentItem() != null) {
			loadAndStartPlaying(state.getCurrentItem(), 0L, false);
		}

		markStateRestoreAttempted();
		LOG.info("Restored {}: {}.", getUid(), state);
	}

	protected PlayerState getRestorePositionState () {
		return this.restorePositionState;
	}

	protected void clearRestorePositionState () {
		this.restorePositionState = null;
	}

	public static PlayState transportIntoToPlayState (final TransportInfo ti) {
		if (ti == null) return PlayState.STOPPED;
		if (ti.getCurrentTransportStatus() == TransportStatus.OK) {
			switch (ti.getCurrentTransportState()) {
				case PLAYING:
				case RECORDING:
					return PlayState.PLAYING;
				case PAUSED_PLAYBACK:
				case PAUSED_RECORDING:
					return PlayState.PAUSED;
				case TRANSITIONING:
				case CUSTOM:
					return PlayState.LOADING;
				case STOPPED:
				case NO_MEDIA_PRESENT:
					return PlayState.STOPPED;
			default:
				break;
			}
		}
		return PlayState.STOPPED;
	}

}
