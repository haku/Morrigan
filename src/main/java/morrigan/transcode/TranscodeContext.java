package morrigan.transcode;

import morrigan.config.Config;
import morrigan.player.contentproxy.ContentProxy;

public class TranscodeContext {

	public final Config config;
	public final FfprobeCache ffprobeCache;
	public final ContentProxy contentProxy;

	public TranscodeContext(final Config config, final ContentProxy contentProxy) {
		this(config, contentProxy, FfprobeCache.INSTANCE);
	}

	public TranscodeContext(final Config config, final ContentProxy contentProxy, final FfprobeCache ffprobeCache) {
		this.config = config;
		this.contentProxy = contentProxy;
		this.ffprobeCache = ffprobeCache;
	}

}
