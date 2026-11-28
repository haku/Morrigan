package morrigan.media;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.List;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameter;
import org.junit.runners.Parameterized.Parameters;

import faecommon.media.ArtistInfoGuesser.ArtistInfo;
import faecommon.media.ArtistInfoGuesser.Confidence;
import morrigan.model.media.ItemTags;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaTag;
import morrigan.model.media.MediaTagClassification;
import morrigan.model.media.MediaTagType;
import morrigan.model.media.internal.ItemTagsImpl;
import morrigan.model.media.internal.MediaTagClassificationImpl;
import morrigan.model.media.internal.MediaTagImpl;

@RunWith(Parameterized.class)
public class ArtistInfoProviderTest {

	private static final ArtistInfo ARTIST_ALBUM_TITLE = new ArtistInfo("Artist", "Album", "Title", Confidence.OK);
	private static final ArtistInfo ARTIST_TITLE = new ArtistInfo("Artist", null, "Title", Confidence.OK);
	private static final ArtistInfo ALBUM_TITLE = new ArtistInfo(null, "Album", "Title", Confidence.OK);

	private ArtistInfoProvider undertest;

	@Before
	public void before() throws Exception {
		this.undertest = new ArtistInfoProvider();
	}

	@Parameters(name = "{index}: {1} {2} = {0}")
	public static Collection<Object[]> params() {
		return Arrays.asList(new Object[][] {
			// basics.
			{null, "a/b.ogg", List.of()},
			{ARTIST_ALBUM_TITLE, "a/Artist - Album - 01 - Title.ogg", List.of()},

			// adding to filename bumps confidence.
			{ARTIST_ALBUM_TITLE, "a/Album - 01 - Title.ogg", List.of(tag("artist=Artist"))},

			// override album.
			{ALBUM_TITLE, "a/Wrong Album - 01 - Title.ogg", List.of(tag("album=Album"))},

			// mix and match manual and embedded tags.
			{ARTIST_ALBUM_TITLE, "a/foo.ogg", List.of(tag("artist=Artist"), tag("album=Album"), tag("title=Title"))},
			{ARTIST_ALBUM_TITLE, "a/foo.ogg", List.of(tagWithCls("Artist", "ARTIST"), tagWithCls("Album", "ALBUM"), tagWithCls("Title", "TITLE"))},
			{ARTIST_ALBUM_TITLE, "a/foo.ogg", List.of(tagWithCls("Artist", "ARTIST"), tagWithCls("Album", "ALBUM"), tag("title=Title"))},
			{ARTIST_ALBUM_TITLE, "a/foo.ogg", List.of(tagWithCls("Artist", "ARTIST"), tag("album=Album"), tag("title=Title"))},

			// but if artist and title are manual, ignore album tag.
			{ARTIST_TITLE, "a/foo.ogg", List.of(tag("artist=Artist"), tagWithCls("Album", "ALBUM"), tag("title=Title"))},

			// discards low confidence album when artist is specified manually.
			{ARTIST_TITLE, "a/Album - Title.ogg", List.of(tag("artist=Artist"))},

			// clear bad album to nothing.
			{ARTIST_TITLE, "a/Artist - Album - Title.ogg", List.of(tag("album="))},

			// if there is a tag that is "Something - Something else" it is likely artist and title.
			{ARTIST_TITLE, "some.dir.of.suff/some.file.ext", List.of(tag("Artist - Title"))},
			{ARTIST_TITLE, "some.dir.of.suff/Something - Else.ext", List.of(tag("Artist - Title"))},
		});
	}

	@Parameter(0)
	public ArtistInfo expected;

	@Parameter(1)
	public String filepath;

	@Parameter(2)
	public List<MediaTag> tags;

	@Test
	public void itTests() throws Exception {
		final MediaItem item = mock(MediaItem.class);

		final ItemTags itags = ItemTagsImpl.wrap(this.tags);
		when(item.getFilepath()).thenReturn(this.filepath);
		when(item.readTags()).thenReturn(itags);

		assertEquals(this.expected, this.undertest.getInfo(item));
	}

	private static MediaTag tag(final String tag) {
		return mkTag(tag, MediaTagType.MANUAL, null, false, new Date());
	}

	private static MediaTag tagWithCls(final String tag, final String cls) {
		return mkTag(tag, MediaTagType.AUTOMATIC, new MediaTagClassificationImpl(0, cls), false, new Date());
	}

	private static MediaTag mkTag(final String tag, final MediaTagType type, final MediaTagClassification cls, final boolean deleted, final Date date) {
		return new MediaTagImpl(0, tag, type, cls, date, deleted);
	}

}
