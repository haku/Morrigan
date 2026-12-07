package morrigan.model.media.internal;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.File;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.FileUtils;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import faecommon.servlet.MockHttpServletRequest;
import faecommon.servlet.MockHttpServletResponse;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaList;

public class LocalMediaContentServerTest {

	@Rule public TemporaryFolder tmp = new TemporaryFolder();

	private MediaList list;
	private LocalMediaContentServer undertest;

	private MockHttpServletRequest req;
	private MockHttpServletResponse resp;

	private File file;
	private MediaItem item;

	@Before
	public void before() throws Exception {
		this.list = mock(MediaList.class);
		this.undertest = new LocalMediaContentServer(this.list);

		this.req = new MockHttpServletRequest();
		this.resp = new MockHttpServletResponse();

		this.file = this.tmp.newFile();
		this.item = mock(MediaItem.class);
		when(this.item.getFilepath()).thenReturn(this.file.getAbsolutePath());
		when(this.item.getMimeType()).thenReturn("video/mp4");
		when(this.list.getByFile(this.item.getFilepath())).thenReturn(this.item);
		FileUtils.writeStringToFile(this.file, "1234567890", StandardCharsets.UTF_8);
		this.file.setLastModified(1234567890000L);
	}

	@Test
	public void itSupportsHead() throws Exception {
		this.undertest.doHeadOrGet(true, this.req, this.resp, null, this.item.getFilepath());
		assertEquals(200, this.resp.getStatus());
		assertEquals("", this.resp.getOutputAsString());
		assertEquals(10, this.resp.getContentLength());
		assertEquals("video/mp4", this.resp.getContentType());
		assertEquals("Fri, 13 Feb 2009 23:31:30 GMT", this.resp.getHeader("Last-Modified"));
	}

	@Test
	public void itSeres304IfNotModified() throws Exception {
		this.req.addHeader("If-Modified-Since", "Fri, 13 Feb 2009 23:31:30 GMT");
		this.undertest.doHeadOrGet(false, this.req, this.resp, null, this.item.getFilepath());
		assertEquals(304, this.resp.getStatus());

		this.resp.reset();
		this.req.addHeader("If-Modified-Since", "Fri, 13 Feb 2009 23:31:31 GMT");
		this.undertest.doHeadOrGet(false, this.req, this.resp, null, this.item.getFilepath());
		assertEquals(304, this.resp.getStatus());
	}

	@Test
	public void itServesRequest() throws Exception {
		this.req.addHeader("If-Modified-Since", "Fri, 13 Feb 2009 23:31:29 GMT");

		this.undertest.doHeadOrGet(false, this.req, this.resp, null, this.item.getFilepath());
		assertEquals(200, this.resp.getStatus());
		assertEquals("1234567890", this.resp.getOutputAsString());
		assertEquals(10, this.resp.getContentLength());
		assertEquals("video/mp4", this.resp.getContentType());
		assertEquals(null, this.resp.getHeader("Accept-Ranges"));
		assertEquals(null, this.resp.getHeader("Content-Range"));
		assertEquals("Fri, 13 Feb 2009 23:31:30 GMT", this.resp.getHeader("Last-Modified"));
	}

	@Test
	public void itServesRangeRequest() throws Exception {
		this.req.addHeader("Range", "bytes=3-7");

		this.undertest.doHeadOrGet(false, this.req, this.resp, null, this.item.getFilepath());
		assertEquals(206, this.resp.getStatus());
		assertEquals("45678", this.resp.getOutputAsString());
		assertEquals(5, this.resp.getContentLength());
		assertEquals("bytes", this.resp.getHeader("Accept-Ranges"));
		assertEquals("bytes 3-7/10", this.resp.getHeader("Content-Range"));
		assertEquals("Fri, 13 Feb 2009 23:31:30 GMT", this.resp.getHeader("Last-Modified"));
	}

}
