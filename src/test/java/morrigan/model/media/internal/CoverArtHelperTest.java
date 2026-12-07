package morrigan.model.media.internal;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import morrigan.model.media.MediaItem;

public class CoverArtHelperTest {

	@Rule public TemporaryFolder tmp = new TemporaryFolder();

	private MediaItem item;
	private final List<MediaItem> pics = new ArrayList<>();

	@Before
	public void before () throws Exception {
		this.item = new TestItem(this.tmp.newFile("testItem.ogg").getAbsolutePath());
	}

	@Test
	public void itReturnsNullForNoMatch () throws Exception {
		assertEquals(null, CoverArtHelper.findCoverArt(this.item, this.pics));
	}

	@Test
	public void itReturnsNullWhenNoBetterOptions () throws Exception {
		givenNoise();
		assertEquals(null, CoverArtHelper.findCoverArt(this.item, this.pics));
	}

	@Test
	public void itFindsCoverWithSameNameButJpgExt () throws Exception {
		givenCoverNoise();
		givenPic("testItem thumb.jpg");
		final TestItem cover = givenPic("testItem.jpg");
		assertEquals(cover, CoverArtHelper.findCoverArt(this.item, this.pics));
	}

	@Test
	public void itFindsCoverWithSameNameButJpgExtMixedCase () throws Exception {
		givenCoverNoise();
		final TestItem cover = givenPic("testItem.jpG");
		assertEquals(cover, CoverArtHelper.findCoverArt(this.item, this.pics));
	}

	@Test
	public void itFindsCoverWithSameNameButMixedCaseAndJpgExt () throws Exception {
		givenCoverNoise();
		final TestItem cover = givenPic("TestItem.jpg");
		assertEquals(cover, CoverArtHelper.findCoverArt(this.item, this.pics));
	}

	@Test
	public void itFindsCoverWithSameNameStartAndJpgExt () throws Exception {
		givenCoverNoise();
		final TestItem cover = givenPic("testItem thumb.jpg");
		assertEquals(cover, CoverArtHelper.findCoverArt(this.item, this.pics));
	}

	@Test
	public void itFindsCoverWithSameNameButJpegExt () throws Exception {
		givenCoverNoise();
		final TestItem cover = givenPic("testItem.jpeg");
		assertEquals(cover, CoverArtHelper.findCoverArt(this.item, this.pics));
	}

	@Test
	public void itFindsCoverWithSameNameButGifExt () throws Exception {
		givenCoverNoise();
		final TestItem cover = givenPic("testItem.gif");
		assertEquals(cover, CoverArtHelper.findCoverArt(this.item, this.pics));
	}

	@Test
	public void itFindsCoverWithSameNameButPngExt () throws Exception {
		givenCoverNoise();
		final TestItem cover = givenPic("testItem.png");
		assertEquals(cover, CoverArtHelper.findCoverArt(this.item, this.pics));
	}

	@Test
	public void itFindsCoverCalledCover () throws Exception {
		givenNoise();
		final TestItem cover = givenPic("cover.jpg");
		assertEquals(cover, CoverArtHelper.findCoverArt(this.item, this.pics));
	}

	@Test
	public void itFindsCoverCalledCoverMixedCase () throws Exception {
		givenNoise();
		final TestItem cover = givenPic("coVeR.jpg");
		assertEquals(cover, CoverArtHelper.findCoverArt(this.item, this.pics));
	}

	@Test
	public void itFindsCoverCalledAlbum () throws Exception {
		givenNoise();
		final TestItem cover = givenPic("album.jpg");
		assertEquals(cover, CoverArtHelper.findCoverArt(this.item, this.pics));
	}

	@Test
	public void itFindsCoverCalledFolderOverCover () throws Exception {
		givenNoise();
		this.tmp.newFile("cover.jpg");
		this.tmp.newFile("album.jpg");
		final TestItem cover = givenPic("folder.jpg");
		assertEquals(cover, CoverArtHelper.findCoverArt(this.item, this.pics));
	}

	@Test
	public void itFindsCoverForAlbum () throws Exception {
		givenNoise();

		final TestItem coverItem = new TestItem(this.tmp.newFile("cover.jpg").getAbsolutePath());
		this.pics.add(coverItem);

		assertEquals(coverItem, CoverArtHelper.findCoverArt(this.pics));
	}

	@Test
	public void itFindsCoverForAlbumByFallingBackToFirstPic () throws Exception {
		final Collection<MediaItem> albumPics = new LinkedHashSet<>();

		final TestItem coverItem = new TestItem(this.tmp.newFile("somethinG.jPg").getAbsolutePath());
		albumPics.add(coverItem);

		assertEquals(coverItem, CoverArtHelper.findCoverArt(albumPics));
	}

	private void givenCoverNoise() throws IOException {
		givenNoise();
		for (final String ext : new String[] { "jpg", "png", "gif" }) {
			for (final String name : new String[] { "cover", "album", "folder" }) {
				givenPic(name + "." + ext);
			}
		}
	}

	private void givenNoise() throws IOException {
		givenPic("something.jpg");
	}

	private TestItem givenPic(final String name) throws IOException {
		TestItem p = new TestItem(this.tmp.newFile(name).getAbsolutePath());
		this.pics.add(p);
		return p;
	}

	private static class TestItem extends DefaultMediaItem {

		public TestItem (final String filePath) {
			super(filePath, null);
		}

	}

}
