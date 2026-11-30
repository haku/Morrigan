package morrigan.transcode;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.File;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import morrigan.config.Config;
import morrigan.util.MimeType;

public class TranscodeProfileTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private Config config;
	private TranscodeContext context;

	@Before
	public void before() throws Exception {
		this.config = new Config(this.tmp.getRoot());
		this.context = new TranscodeContext(this.config, null);
	}

	@Test
	public void itHasNotSuddenlyChangedCacheFileNamePattern() throws Exception {
		final TranscodeInput input = mock(TranscodeInput.class);
		when(input.getMediaLocation()).thenReturn("/foo/bar/something.somevideo");
		final File actual = TranscodeProfile.cacheFile(this.context, input, Transcode.COMMON_AUDIO_ONLY, MimeType.M4A);
		assertEquals("d7e3099f01611d61603a80818389f8f8_common_audio_only.m4a", actual.getName());
	}

}
