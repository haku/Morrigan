package morrigan.sshui;

import java.util.concurrent.ExecutorService;

import morrigan.config.Config;
import morrigan.model.media.MediaFactory;
import morrigan.player.PlayerReader;
import morrigan.tasks.AsyncTasksRegister;
import morrigan.transcode.TranscodeContext;
import morrigan.transcode.Transcoder;

public class MnContext {

	private final PlayerReader playerReader;
	private final MediaFactory mediaFactory;
	private final AsyncTasksRegister asyncTasksRegister;
	private final TranscodeContext transcodeContext;
	private final Transcoder transcoder;
	private final Config config;
	private final UserPrefs userPrefs;
	private final ExecutorService unreliableEs;

	public MnContext (
			final PlayerReader playerReader,
			final MediaFactory mediaFactory,
			final AsyncTasksRegister asyncTasksRegister,
			final TranscodeContext transcodeContext,
			final Transcoder transcoder,
			final Config config,
			final UserPrefs userPrefs,
			final ExecutorService bgEs) {
		this.playerReader = playerReader;
		this.mediaFactory = mediaFactory;
		this.asyncTasksRegister = asyncTasksRegister;
		this.transcodeContext = transcodeContext;
		this.transcoder = transcoder;
		this.config = config;
		this.userPrefs = userPrefs;
		this.unreliableEs = bgEs;
	}

	public PlayerReader getPlayerReader () {
		return this.playerReader;
	}

	public MediaFactory getMediaFactory () {
		return this.mediaFactory;
	}

	public AsyncTasksRegister getAsyncTasksRegister () {
		return this.asyncTasksRegister;
	}

	public TranscodeContext getTranscodeContext() {
		return this.transcodeContext;
	}

	public Transcoder getTranscoder() {
		return this.transcoder;
	}

	public Config getConfig() {
		return this.config;
	}

	public UserPrefs getUserPrefs () {
		return this.userPrefs;
	}

	public ExecutorService getUnreliableEs () {
		return this.unreliableEs;
	}

}
