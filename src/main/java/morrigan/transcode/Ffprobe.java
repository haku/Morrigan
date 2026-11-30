package morrigan.transcode;

import java.io.IOException;

import morrigan.util.ProcessHelper;

public class Ffprobe {

	private static Boolean isAvailable = null;

	public static boolean isAvailable () {
		if (isAvailable == null) {
			try {
				isAvailable = ProcessHelper.runAndWait("ffprobe", "-version").size() > 0;
			}
			catch (final IOException e) {
				isAvailable = false;
			}
		}
		return isAvailable.booleanValue();
	}

	private static void checkAvailable() throws IOException {
		if (!isAvailable()) throw new IOException("ffprobe not avilable.");
	}

	/**
	 * Will not return null.
	 * Hidden so that FfprobeCache is used.
	 */
	static FfprobeInfo inspect (final String mediaLocation, final long mediaLastModified) throws IOException {
		checkAvailable();
		final FfprobeParser parser = new FfprobeParser(mediaLastModified);
		ProcessHelper.runAndWait(new String[] {
				"ffprobe",
				"-hide_banner",
				"-show_streams",
				"-show_format",
				"-print_format", "flat",
				mediaLocation
		}, parser);
		return parser.build();
	}

}
