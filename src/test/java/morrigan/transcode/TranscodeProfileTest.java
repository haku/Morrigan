package morrigan.transcode;

import org.junit.Before;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

import morrigan.config.Config;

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

	// TODO what tests would actually been useful here?

}
