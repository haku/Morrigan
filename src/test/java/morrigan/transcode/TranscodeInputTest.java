package morrigan.transcode;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigInteger;

import org.junit.Before;
import org.junit.Test;

import morrigan.model.media.ItemTags;
import morrigan.model.media.MediaItem;

public class TranscodeInputTest {

	private MediaItem item;

	@Before
	public void before() throws Exception {
		this.item = mock(MediaItem.class);
	}

	@Test
	public void itHasNotSuddenlyChangedCacheFileNamePattern() throws Exception {
		when(this.item.getFilepath()).thenReturn("/foo/bar/something.somevideo");
		final TranscodeInput input = new TranscodeInput(this.item, ItemTags.EMPTY, null);
		assertEquals("d7e3099f01611d61603a80818389f8f8_common_audio_only", input.cacheKey(Transcode.COMMON_AUDIO_ONLY));
	}

	@Test
	public void itZeroPadsRemoteSha1CacheKey() throws Exception {
		when(this.item.hasRemoteLocation()).thenReturn(true);
		when(this.item.getSha1()).thenReturn(new BigInteger("123456", 16));
		final TranscodeInput input = new TranscodeInput(this.item, ItemTags.EMPTY, null);
		assertEquals("0000000000000000000000000000000000123456_common_audio_only", input.cacheKey(Transcode.COMMON_AUDIO_ONLY));
	}

}
