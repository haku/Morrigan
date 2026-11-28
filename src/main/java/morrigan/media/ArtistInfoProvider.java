package morrigan.media;

import java.io.File;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

import faecommon.media.ArtistInfoGuesser;
import faecommon.media.ArtistInfoGuesser.ArtistInfo;
import faecommon.media.ArtistInfoGuesser.Confidence;
import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.ItemTags;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaTag;
import morrigan.model.media.internal.TrackTagHelper;

public class ArtistInfoProvider {

	private static final String ARTIST_PREFIX = "artist=";
	private static final String ALBUM_PREFIX = "album=";
	private static final String TITLE_PREFIX = "title=";

	private static final Pattern ARTIST_TITLE_PATTERN = Pattern.compile(
			"^(?<artist>.+?) - (?<title>.+?)$");

	public ArtistInfo getInfo(final MediaItem item) throws MorriganException {
		Confidence confidence = null;
		String artist = null;
		String album = null;
		String title = null;

		final ItemTags tags = item.readTags();

		// Manual tags are best source of info.
		if (artist == null) {
			final MediaTag t = tags.newestStartingWith(ARTIST_PREFIX);
			if (usable(t)) artist = t.getTag().substring(ARTIST_PREFIX.length());
		}
		if (album == null) {
			final MediaTag t = tags.newestStartingWith(ALBUM_PREFIX);
			if (usable(t)) album = t.getTag().substring(ALBUM_PREFIX.length());
		}
		if (title == null) {
			final MediaTag t = tags.newestStartingWith(TITLE_PREFIX);
			if (usable(t)) title = t.getTag().substring(TITLE_PREFIX.length());
		}

		// if any of these have been specified manually, assume outcome is intentional.
		if (title != null || artist != null || album != null) confidence = Confidence.OK;

		// see if file name guessing can positively fill in any gaps.
		final ArtistInfo guess;
		if ((artist == null || album == null || title == null) && item.getFilepath() != null) {
			guess = ArtistInfoGuesser.read(new File(item.getFilepath()));

			// if OK, then fill any missing.
			if (guess.hasConfidence(Confidence.OK)) {
				if (artist == null) artist = guess.getArtist();
				if (album == null) album = guess.getAlbum();
				if (title == null) title = guess.getTitle();

				// if guess is OK, confidence is OK.
				confidence = Confidence.OK;
			}
		}
		else {
			// either all of artist / album / title already filled, or no file to guess from.
			guess = null;
		}

		// if none of that worked or still dubious, have a go from embedded file tags.
		// file name is more trustworthy than tags, but tags are a useful fallback.
		if (confidence == null || confidence.isWorseThan(Confidence.OK) || artist == null || title == null) {
			if (artist == null) {
				final MediaTag t = tags.newestTagWithCls(TrackTagHelper.ARTIST_CLS);
				if (usable(t)) artist = t.getTag();
			}
			if (album == null) {
				final MediaTag t = tags.newestTagWithCls(TrackTagHelper.ALBUM_CLS);
				if (usable(t)) album = t.getTag();
			}
			if (title == null) {
				final MediaTag t = tags.newestTagWithCls(TrackTagHelper.TITLE_CLS);
				if (usable(t)) title = t.getTag();
			}

			// if have title and one of artist of album from the above, confidence is likely OK.
			if (title != null && (artist != null || album != null)) confidence = Confidence.OK;
		}

		if ((confidence == null || confidence.isWorseThan(Confidence.OK) || title == null) && guess != null && guess.hasConfidence(Confidence.MAYBE)) {
			if (artist == null) artist = guess.getArtist();
			if (album == null) album = guess.getAlbum();
			if (title == null) title = guess.getTitle();

			// if guess is MAYBE, confidence is at least MAYBE.
			confidence = bestof(confidence, Confidence.MAYBE);
		}

		// maybe an "artist - title" tag?
		if ((artist == null && title == null) || confidence == null || confidence.isWorseThan(Confidence.OK)) {
			for (final MediaTag t : tags.tags()) {
				final Matcher m = ARTIST_TITLE_PATTERN.matcher(t.getTag());
				if (m.matches()) {
					artist = m.group("artist");
					title = m.group("title");
					confidence = Confidence.OK;
					break;
				}
			}
		}

		artist = StringUtils.trimToNull(artist);
		album = StringUtils.trimToNull(album);
		title = StringUtils.trimToNull(title);

		if (title == null) return null;  // title is mandatory.
		return new ArtistInfo(artist, album, title, confidence);
	}

	private static boolean usable(final MediaTag t) {
		return t != null && !t.isDeleted() && StringUtils.isNotBlank(t.getTag());
	}

	private static Confidence bestof(final Confidence a, final Confidence b) {
		if (a == null) return b;
		return a.isBetterThan(b) ? a : b;
	}

}
