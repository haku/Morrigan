package morrigan.transcode;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import morrigan.config.Config;
import morrigan.model.media.ItemTags;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaTagType;
import morrigan.model.media.internal.ItemTagsImpl;
import morrigan.model.media.test.TestMediaDb;
import morrigan.player.contentproxy.ContentProxy;
import morrigan.util.MimeType;

public class TranscodeTest {

	@Rule public TemporaryFolder tmp = new TemporaryFolder();
	private TestMediaDb testDb;
	private FfprobeCache ffprobeCache;
	private ContentProxy contentProxy;
	private TranscodeContext context;

	@Before
	public void before () throws Exception {
		this.testDb = new TestMediaDb(this.tmp);
		this.ffprobeCache = mock(FfprobeCache.class);
		this.contentProxy = mock(ContentProxy.class);
		this.context = new TranscodeContext(new Config(this.tmp.getRoot()), this.contentProxy, this.ffprobeCache);
	}

	@Test
	public void itDoesNotTranscodeIfAlreadyAllowedType() throws Exception {
		assertEquals(null, Transcode.COMMON_AUDIO_ONLY.profileForItem(this.context, this.testDb, this.testDb.addTestTrack(MimeType.MP3), ItemTags.EMPTY));
		assertEquals(null, Transcode.COMMON_AUDIO_ONLY.profileForItem(this.context, this.testDb, this.testDb.addTestTrack(MimeType.M4A), ItemTags.EMPTY));
		assertEquals(null, Transcode.COMMON_AUDIO_ONLY.profileForItem(this.context, this.testDb, this.testDb.addTestTrack(MimeType.OGA), ItemTags.EMPTY));
		assertEquals(null, Transcode.COMMON_AUDIO_ONLY.profileForItem(this.context, this.testDb, this.testDb.addTestTrack(MimeType.OGG), ItemTags.EMPTY));
		assertEquals(null, Transcode.COMMON_AUDIO_ONLY.profileForItem(this.context, this.testDb, this.testDb.addTestTrack(MimeType.OPUS), ItemTags.EMPTY));
		assertEquals(null, Transcode.COMMON_AUDIO_ONLY.profileForItem(this.context, this.testDb, this.testDb.addTestTrack(MimeType.FLAC), ItemTags.EMPTY));
		assertEquals(null, Transcode.COMMON_AUDIO_ONLY.profileForItem(this.context, this.testDb, this.testDb.addTestTrack(MimeType.WAV), ItemTags.EMPTY));

		assertEquals(null, Transcode.MOBILE_AUDIO.profileForItem(this.context, this.testDb, this.testDb.addTestTrack(MimeType.MP3), ItemTags.EMPTY));
		assertEquals(null, Transcode.MOBILE_AUDIO.profileForItem(this.context, this.testDb, this.testDb.addTestTrack(MimeType.M4A), ItemTags.EMPTY));
		assertEquals(null, Transcode.MOBILE_AUDIO.profileForItem(this.context, this.testDb, this.testDb.addTestTrack(MimeType.OGA), ItemTags.EMPTY));
		assertEquals(null, Transcode.MOBILE_AUDIO.profileForItem(this.context, this.testDb, this.testDb.addTestTrack(MimeType.OGG), ItemTags.EMPTY));
		assertEquals(null, Transcode.MOBILE_AUDIO.profileForItem(this.context, this.testDb, this.testDb.addTestTrack(MimeType.OPUS), ItemTags.EMPTY));
	}

	@Test
	public void itUsesCorrectTranscodeOutputType() throws Exception {
		final MediaItem item = this.testDb.addTestTrack(MimeType.AVI);
		mockFfprobe(item, null, 1000L);
		final TranscodeProfile profile = Transcode.COMMON_AUDIO_ONLY.profileForItem(this.context, this.testDb, item, ItemTags.EMPTY);
		assertEquals(MimeType.M4A, profile.getOutputMimeType());
		assertEquals(".m4a", profile.getTmpFileExt());
	}

	@Test
	public void itDoesExtractionIfVideoWithAllowedType() throws Exception {
		final MediaItem item = this.testDb.addTestTrack(MimeType.MKV);
		mockFfprobe(item, "opus", 1000L);
		final TranscodeProfile profile = Transcode.MOBILE_AUDIO.profileForItem(this.context, this.testDb, item, ItemTags.EMPTY);
		assertEquals(MimeType.OPUS, profile.getOutputMimeType());
		assertEquals(".ogg", profile.getTmpFileExt());

		final String[] cmd = profile.transcodeCmd(this.tmp.newFile("foo" + profile.getTmpFileExt()));
		assertThat(Arrays.toString(cmd), containsString(", -vn, -acodec, copy,"));
	}

	@Test
	public void itAlwaysUsesFallbackTypeWhenUsingFilters() throws Exception {
		final MediaItem item = this.testDb.addTestTrack(MimeType.MKV);
		this.testDb.addTag(item, "af=volume=10dB", MediaTagType.MANUAL, "");
		mockFfprobe(item, "opus", 1000L);
		final TranscodeProfile profile = Transcode.MOBILE_AUDIO.profileForItem(this.context, this.testDb, item, ItemTagsImpl.forItem(this.testDb, item));
		assertEquals(MimeType.M4A, profile.getOutputMimeType());
		assertEquals(".m4a", profile.getTmpFileExt());

		final String[] cmd = profile.transcodeCmd(this.tmp.newFile("foo" + profile.getTmpFileExt()));
		assertThat(Arrays.toString(cmd), containsString(", -vn, -c:a, libfdk_aac, -vbr, 5,"));
	}

	@Test
	public void itTranscodesFromOtherType() throws Exception {
		final MediaItem item = this.testDb.addTestTrack(MimeType.FLAC);
		mockFfprobe(item, null, 1000L);
		final TranscodeProfile profile = Transcode.MOBILE_AUDIO.profileForItem(this.context, this.testDb, item, ItemTags.EMPTY);
		assertEquals(MimeType.M4A, profile.getOutputMimeType());
		assertEquals(".m4a", profile.getTmpFileExt());

		final String[] cmd = profile.transcodeCmd(this.tmp.newFile("foo" + profile.getTmpFileExt()));
		assertThat(Arrays.toString(cmd), containsString(", -vn, -c:a, libfdk_aac, -vbr, 5,"));
	}

	@Test
	public void itTrimsFiles() throws Exception {
		final MediaItem item = this.testDb.addTestTrack(this.tmp.newFile("foo.mkv"));
		this.testDb.addTag(item, "trim_end=3:32", MediaTagType.MANUAL, "");
		mockFfprobe(item, null, 315000L);
		final TranscodeProfile profile = Transcode.COMMON_AUDIO_ONLY.profileForItem(this.context, this.testDb, item, ItemTagsImpl.forItem(this.testDb, item));

		final String[] cmd = profile.transcodeCmd(this.tmp.newFile("foo" + profile.getTmpFileExt()));
		assertThat(Arrays.toString(cmd), containsString(", -ss, 0,"));
		assertThat(Arrays.toString(cmd), containsString(", -to, 212,"));

		final Transcoder transcoder = new Transcoder("unittest") {
			@Override
			protected void runTranscodeCmd(TranscodeProfile tProfile, File outputFile) throws IOException {
				when(TranscodeTest.this.ffprobeCache.inspectFile(outputFile)).thenReturn(new FfprobeInfo(0L, Collections.emptySet(), Collections.emptySet(), 212000L));
			}
		};
		transcoder.transcodeToFile(profile);
	}

	private void mockFfprobe(final MediaItem item, String codec, Long durationMillis) throws IOException {
		final HashSet<String> codecs = new HashSet<>();
		if (codec != null) codecs.add(codec);
		when(this.ffprobeCache.inspectInput(isA(TranscodeInput.class))).thenReturn(new FfprobeInfo(1234567890L, codecs, Collections.emptySet(), durationMillis));
	}

}
