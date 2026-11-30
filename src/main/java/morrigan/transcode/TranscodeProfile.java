package morrigan.transcode;

import java.io.File;
import java.io.IOException;
import java.util.Date;

import morrigan.model.exceptions.MorriganException;
import morrigan.util.ChecksumHelper;
import morrigan.util.MimeType;

public abstract class TranscodeProfile {

	protected final TranscodeContext context;
	protected final TranscodeInput input;
	private final Transcode transcode;
	private final MimeType outputMimeType;

	protected TranscodeProfile (final TranscodeContext context, final TranscodeInput input, final Transcode transcode, final MimeType outputMimeType) {
		this.context = context;
		this.input = input;
		if (transcode == null) throw new IllegalArgumentException("Transcode required.");
		if (outputMimeType == null) throw new IllegalArgumentException("outputMimeType required.");
		this.transcode = transcode;
		this.outputMimeType = outputMimeType;
	}

	@Override
	public String toString() {
		return String.format("TranscodeProfile{%s}", this.input);
	}

	public TranscodeInput getInput() {
		return this.input;
	}

	public MimeType getOutputMimeType () {
		return this.outputMimeType;
	}

	public String getTranscodedTitle () {
		return this.input.getTitle() + "." + this.outputMimeType.getOutputExt();
	}

	/**
	 * File may not exist or may be out of date.
	 * Always call transcodeToFile() beforehand to ensure it if fresh.
	 */
	public File getCacheFileEvenIfItDoesNotExist () {
		return cacheFile(this.context, this.input, this.transcode, this.outputMimeType);
	}

	public File getCacheFileIfFresh () throws MorriganException, IOException {
		final File cacheFile = getCacheFileEvenIfItDoesNotExist();
		if (!cacheFile.exists()) return null;

		final long inFileLastModified = this.input.getLastModifiedMillis();
		if (cacheFile.lastModified() < inFileLastModified) {
			return null;
		}

		final Date newest = ConfigTag.newest(this.input.getTags());
		if (newest != null && newest.getTime() > cacheFile.lastModified()) {
			return null;
		}

		return cacheFile;
	}

	protected static File cacheFile (final TranscodeContext context, final TranscodeInput input, final Transcode transcode, final MimeType mimeType) {
		return cacheFile(context, cacheFileNameWithoutExtension(input.getMediaLocation(), transcode), mimeType);
	}

	protected static File cacheFile (final TranscodeContext context, final String nameWithoutExtension, final MimeType mimeType) {
		return new File(context.config.getTranscodedDir(), nameWithoutExtension + "." + mimeType.getOutputExt());
	}

	protected static String cacheFileNameWithoutExtension (final String inputMediaLocation, final Transcode transcode) {
		// TODO use better hash?
		return ChecksumHelper.md5(inputMediaLocation).toString(16) + "_" + transcode.getSymbolicName();
	}

	/**
	 * Includes leading dot.
	 */
	protected String getTmpFileExt () {
		return "." + this.outputMimeType.getOutputExt();
	}

	/**
	 * Stop time in seconds relative to start of file.
	 */
	protected Long getTrimEndTimeSeconds () {
		final ItemConfigTag t = ConfigTag.TRIM_END.read(this.input.getTags());
		if (t == null) return null;
		return t.parseAsDuration();
	}

	protected String getAudioFilter() {
		final ItemConfigTag t = ConfigTag.AUDIO_FILTER.read(this.input.getTags());
		if (t == null) return null;
		return t.parseAsString();
	}

	/**
	 * Cmd must write to cache file.
	 */
	protected abstract String[] transcodeCmd (final File outputFile) throws IOException;

}
