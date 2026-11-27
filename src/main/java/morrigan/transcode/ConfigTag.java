package morrigan.transcode;

import java.util.Date;

import morrigan.model.media.ItemTags;
import morrigan.model.media.MediaTag;

public enum ConfigTag {
	/**
	 *  time duration, e.g. 1:23
	 */
	TRIM_END("trim_end="),
	/**
	 * Value for ffmpeg's `-filter:a`, e.g. `dynaudnorm=s=4`.
	 */
	AUDIO_FILTER("af="),
	;

	private final String prefix;

	private ConfigTag (final String prefix) {
		this.prefix = prefix;
	}

	public String getPrefix () {
		return this.prefix;
	}

	/**
	 * Note: Will return an object for a deleted tag.
	 * So that a tag last modified date can be determined.
	 */
	public ItemConfigTag read(final ItemTags tags) {
		final MediaTag newest = tags.newestStartingWith(this.prefix);
		if (newest == null) return null;
		return new ItemConfigTag(this, newest);
	}

	public boolean isPresent(final ItemTags tags) {
		final ItemConfigTag ict = read(tags);
		return (ict != null && ict.isPresent());
	}

	public static boolean isAnyPresent(final ItemTags tags) {
		for (final ConfigTag ct : ConfigTag.values()) {
			if (ct.isPresent(tags)) return true;
		}
		return false;
	}

	/**
	 * When the last config tag changed, including deleting a config tag.
	 * May return null.
	 */
	public static Date newest (final ItemTags tags) {
		Date newest = null;
		for (final ConfigTag ct : ConfigTag.values()) {
			final ItemConfigTag ict = ct.read(tags);
			final Date ictModified = ict != null ? ict.getLastModified() : null;
			if (ictModified != null) {
				if (newest == null || ictModified.getTime() > newest.getTime()) {
					newest = ictModified;
				}
			}
		}
		return newest;
	}
}
