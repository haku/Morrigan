package morrigan.transcode;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.ItemTags;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaList;
import morrigan.util.MimeType;
import morrigan.util.MnLogger;
import morrigan.util.StringHelper;

public enum Transcode {
	NONE("", "No Transcode") {
		@Override
		public TranscodeProfile profileForItem (final TranscodeContext context, final TranscodeInput input) throws IOException {
			return null;
		}
	},
	COMMON_AUDIO_ONLY("common_audio_only", "Common Audio Only") {
		@Override
		public TranscodeProfile profileForItem (final TranscodeContext context, final TranscodeInput input) throws IOException {
			final String itemMimeType = input.getMimeType();
			final String itemMimeTypeLower = itemMimeType != null ? itemMimeType.toLowerCase(Locale.ENGLISH) : null;

			if (COMMON_AUDIO_TYPES_STRINGS.contains(itemMimeTypeLower) && !ConfigTag.isAnyPresent(input.getTags())) {
				return null;
			}
			return new AudioStreamExtractOrTranscode(context, input, this, MimeType.M4A, COMMON_AUDIO_TYPES);
		}
	},
	MOBILE_AUDIO("mobile_audio", "Mobile Audio") {
		@Override
		public TranscodeProfile profileForItem (final TranscodeContext context, final TranscodeInput input) throws IOException {
			final String itemMimeType = input.getMimeType();
			final String itemMimeTypeLower = itemMimeType != null ? itemMimeType.toLowerCase(Locale.ENGLISH) : null;

			if (MOBILE_AUDIO_TYPES_STRINGS.contains(itemMimeTypeLower) && !ConfigTag.isAnyPresent(input.getTags())) {
				return null;
			}
			return new AudioStreamExtractOrTranscode(context, input, this, MimeType.M4A, MOBILE_AUDIO_TYPES);
		}
	},
	MP3_ONLY("mp3_only", "MP3 Only") {
		@Override
		public TranscodeProfile profileForItem (final TranscodeContext context, final TranscodeInput input) throws IOException {
			if (MimeType.MP3.getMimeType().equalsIgnoreCase(input.getMimeType()) && !ConfigTag.isAnyPresent(input.getTags())) {
				return null;
			}
			return new AudioStreamExtractOrTranscode(context, input, this, MimeType.MP3);
		}
	},
	MP4_COMPATIBLE("mp4_compatible", "MP4 Compatible") {
		@Override
		public TranscodeProfile profileForItem (final TranscodeContext context, final TranscodeInput input) throws IOException {
			final boolean hasConfigTags = ConfigTag.isAnyPresent(input.getTags());

			if (MimeType.MP4.getMimeType().equalsIgnoreCase(input.getMimeType())) {
				// Use existence of cache file to reduce calls to ffprobe.
				if (hasConfigTags
						|| Mp4CompatibleTranscode.cacheFileMp4(context, input, this).exists()
						|| context.ffprobeCache.inspectInput(input).has10BitColour()) {
					return new Mp4CompatibleTranscode(context, input, this);
				}
				return null;
			}
			else if (!hasConfigTags && MimeType.M4A.getMimeType().equalsIgnoreCase(input.getMimeType())) {
				return null;
			}
			else if (!hasConfigTags && MimeType.MP3.getMimeType().equalsIgnoreCase(input.getMimeType())) {
				// Assume anything that can play MP4 can also play MP3.
				return null;
			}
			else if (StringHelper.startsWithIgnoreCase(input.getMimeType(), "video")) {
				return new Mp4CompatibleTranscode(context, input, this);
			}
			else if (StringHelper.startsWithIgnoreCase(input.getMimeType(), "audio")) {
				return new AudioStreamExtractOrTranscode(context, input, this, MimeType.M4A);
			}

			if (hasConfigTags) {
				LOG.w("Track has config tags but can't figure out the right profile: {}", input);
			}
			return null;
		}
	};

	protected static final Set<MimeType> COMMON_AUDIO_TYPES = Collections.unmodifiableSet(EnumSet.of(
			MimeType.MP3, MimeType.M4A, MimeType.OGG, MimeType.OGA, MimeType.OPUS, MimeType.FLAC, MimeType.WAV));
	protected static final Set<String> COMMON_AUDIO_TYPES_STRINGS = COMMON_AUDIO_TYPES.stream()
			.map(m -> m.getMimeType().toLowerCase(Locale.ENGLISH))
			.collect(Collectors.toSet());

	protected static final Set<MimeType> MOBILE_AUDIO_TYPES = Collections.unmodifiableSet(EnumSet.of(
			MimeType.MP3, MimeType.M4A, MimeType.OGG, MimeType.OGA, MimeType.OPUS));
	protected static final Set<String> MOBILE_AUDIO_TYPES_STRINGS = MOBILE_AUDIO_TYPES.stream()
			.map(m -> m.getMimeType().toLowerCase(Locale.ENGLISH))
			.collect(Collectors.toSet());

	private static final MnLogger LOG = MnLogger.make(Transcode.class);

	private final String symbolicName;
	private final String uiName;

	private Transcode (final String symbolicName, final String uiName) {
		this.symbolicName = symbolicName;
		this.uiName = uiName;
	}

	public String getSymbolicName () {
		return this.symbolicName;
	}

	@Override
	public String toString () {
		return this.uiName;
	}

	public TranscodeProfile profileForItem (final TranscodeContext context, final MediaList list, final MediaItem item) throws IOException, MorriganException {
		final TranscodeInput input = TranscodeInput.mkInput(context, list, item);
		return profileForItem(context, input);
	}

	public TranscodeProfile profileForItem (final TranscodeContext context, final MediaList list, final MediaItem item, final ItemTags tags) throws IOException {
		final TranscodeInput input = TranscodeInput.mkInput(context, list, item, tags);
		return profileForItem(context, input);
	}

	/**
	 * Returns null if no transcode is required.
	 * Ideally should be quite quick as its used to determine if a transcode is needed when building API list responses.
	 */
	public abstract TranscodeProfile profileForItem (final TranscodeContext context, final TranscodeInput input) throws IOException;

	/**
	 * Case-insensitive.
	 * Never returns null.
	 */
	public static Transcode parse (final String str) {
		final Transcode t = parseOrNull(str);
		if (t != null) return t;
		throw new IllegalArgumentException("Unknown transcode: " + str);
	}

	/**
	 * Case-insensitive.
	 */
	public static Transcode parseOrNull (final String str) {
		if (StringHelper.blank(str)) return NONE;
		for (final Transcode t : values()) {
			if (t.symbolicName.equalsIgnoreCase(str)) return t;
		}
		for (final Transcode t : values()) {
			if (t.uiName.equalsIgnoreCase(str)) return t;
		}
		return null;
	}

	/**
	 * Does not include first entry.
	 */
	public static String[] symbolicNames() {
		final String[] ret = new String[values().length - 1];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = values()[i + 1].getSymbolicName();
		}
		return ret;
	}

}
