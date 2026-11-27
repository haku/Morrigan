package morrigan.model.media.internal;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.audio.exceptions.CannotReadException;
import org.jaudiotagger.audio.exceptions.CannotReadVideoException;
import org.jaudiotagger.audio.exceptions.InvalidAudioFrameException;
import org.jaudiotagger.audio.exceptions.ReadOnlyFileException;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;
import org.jaudiotagger.tag.TagException;

import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.MediaDb;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaTagType;
import morrigan.util.StringHelper;

public final class TrackTagHelper {

	public static final String ARTIST_CLS = FieldKey.ARTIST.toString();
	public static final String ALBUM_CLS = FieldKey.ALBUM.toString();
	public static final String TITLE_CLS = FieldKey.TITLE.toString();

	/**
	 * http://www.jthink.net/jaudiotagger/tagmapping.html
	 */
	private static final List<FieldKey> INTERESTING_TAGS = Collections.unmodifiableList(Arrays.asList(
		FieldKey.ALBUM,
		FieldKey.ALBUM_ARTIST,
		FieldKey.ARRANGER,
		FieldKey.ARTIST,
		FieldKey.ARTISTS,
		FieldKey.COMPOSER,
		FieldKey.CONDUCTOR,
		FieldKey.COUNTRY,
		FieldKey.DISC_NO,
		FieldKey.DISC_SUBTITLE,
		FieldKey.DJMIXER,
		FieldKey.ENGINEER,
		FieldKey.GENRE,
		FieldKey.LANGUAGE,
		FieldKey.LYRICIST,
		FieldKey.MIXER,
		FieldKey.PRODUCER,
		FieldKey.RECORD_LABEL,
		FieldKey.REMIXER,
		FieldKey.TITLE,
		FieldKey.YEAR));

	private TrackTagHelper () {}

	public static void readTrackTags (final MediaDb itemDb, final MediaItem mlt, final File file) throws IOException, TagException, ReadOnlyFileException, InvalidAudioFrameException, MorriganException {
		final AudioFile af;
		try {
			af = AudioFileIO.read(file);
		}
		catch (final CannotReadVideoException t) {
			return;
		}
		catch (final CannotReadException t) {
			return;
		}

		final Tag tag = af.getTag();
		if (tag == null) return;

		for (final FieldKey fieldKey : INTERESTING_TAGS) {
			if (tag.hasField(fieldKey)) {
				final List<String> values = tag.getAll(fieldKey);
				final String value = longestStipped(values);
				if (StringHelper.notBlank(value)) {
					itemDb.addTag(mlt, value, MediaTagType.AUTOMATIC, fieldKey.toString());
				}
			}
		}
	}

	private static String longestStipped(final List<String> values) {
		String ret = null;
		for (final String val : values) {
			final String v = val.strip();
			if (ret == null || ret.length() < v.length()) ret = v;
		}
		return ret;
	}

}
