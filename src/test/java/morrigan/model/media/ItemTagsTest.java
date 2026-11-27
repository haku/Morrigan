package morrigan.model.media;

import static org.junit.Assert.assertEquals;

import java.util.Date;
import java.util.List;
import java.util.Locale;

import org.junit.Test;

import morrigan.model.media.internal.ItemTagsImpl;
import morrigan.model.media.internal.MediaTagClassificationImpl;
import morrigan.model.media.internal.MediaTagImpl;

public class ItemTagsTest {

	@Test
	public void itFindsNewestWithClass() throws Exception {
		final String cls = "ARTIST";
		final MediaTag t = tagWithCls("My Artist", cls);
		final ItemTags undertest = ItemTagsImpl.wrap(List.of(
				tagWithClsAndDate("My Artist", cls, new Date(System.currentTimeMillis() - 1000L)),
				t,
				deletedTagWithCls("Old Artist", cls),
				tagWithCls("something else", "other class"),
				tag(cls)));
		assertEquals(t, undertest.newestTagWithCls(cls.toLowerCase(Locale.ENGLISH)));

		assertEquals(t, ItemTagsImpl.wrap(List.of(t)).newestTagWithCls(cls));
		assertEquals(null, ItemTagsImpl.wrap(List.of()).newestTagWithCls(cls));
	}

	// TODO test other methods.

	private static MediaTag tag(final String tag) {
		return mkTag(tag, MediaTagType.MANUAL, null, false, new Date());
	}

	private static MediaTag tagWithCls(final String tag, final String cls) {
		return mkTag(tag, MediaTagType.AUTOMATIC, new MediaTagClassificationImpl(0, cls), false, new Date());
	}

	private static MediaTag tagWithClsAndDate(final String tag, final String cls, final Date date) {
		return mkTag(tag, MediaTagType.AUTOMATIC, new MediaTagClassificationImpl(0, cls), false, date);
	}

	private static MediaTag deletedTagWithCls(final String tag, final String cls) {
		return mkTag(tag, MediaTagType.AUTOMATIC, new MediaTagClassificationImpl(0, cls), true, new Date());
	}

	private static MediaTag mkTag(final String tag, final MediaTagType type, final MediaTagClassification cls, final boolean deleted, final Date date) {
		return new MediaTagImpl(0, tag, type, cls, date, deleted);
	}

}
