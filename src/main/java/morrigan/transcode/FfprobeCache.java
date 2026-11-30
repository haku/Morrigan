package morrigan.transcode;

import java.io.File;
import java.io.IOException;

import morrigan.util.LruCache;

public class FfprobeCache {

	public static FfprobeCache INSTANCE = new FfprobeCache();

	private final LruCache<String, FfprobeInfo> cache = new LruCache<>(10000);

	private FfprobeCache() {}

	/**
	 * Will not return null.
	 */
	public FfprobeInfo inspectInput(final TranscodeInput input) throws IOException {
		return inspect(input.getMediaLocation(), input.getLastModifiedMillis());
	}

	public FfprobeInfo inspectFile(final File file) throws IOException {
		return inspect(file.getAbsolutePath(), file.lastModified());
	}

	private FfprobeInfo inspect(final String location, final long lastModified) throws IOException {
		FfprobeInfo info;
		synchronized (this.cache) {
			info = this.cache.get(location);
		}

		if (info != null && info.getFileLastModified() == lastModified) {
			return info;
		}

		info = Ffprobe.inspect(location, lastModified);

		synchronized (this.cache) {
			this.cache.put(location, info);
		}
		return info;
	}

}
