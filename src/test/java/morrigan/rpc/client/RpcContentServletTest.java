package morrigan.rpc.client;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.Before;
import org.junit.Test;

import com.google.protobuf.ByteString;

import faecommon.mediatoadclient.RpcClient;
import faecommon.servlet.MockHttpServletRequest;
import faecommon.servlet.MockHttpServletResponse;
import mediatoad.rpc.MediaGrpc.MediaBlockingStub;
import mediatoad.rpc.MediaToadProto;
import mediatoad.rpc.MediaToadProto.FileExistance;
import mediatoad.rpc.MediaToadProto.HasMediaReply;
import mediatoad.rpc.MediaToadProto.HasMediaRequest;
import mediatoad.rpc.MediaToadProto.MediaItem;
import mediatoad.rpc.MediaToadProto.ReadMediaReply;
import mediatoad.rpc.MediaToadProto.ReadMediaRequest;

public class RpcContentServletTest {

	private static final String LIST_ID = "my-target";

	private RpcClient rpcClient;
	private RpcContentServlet undertest;
	private MockHttpServletRequest req;
	private MockHttpServletResponse resp;
	private MediaBlockingStub stub;

	@Before
	public void before() throws Exception {
		this.rpcClient = mock(RpcClient.class);
		this.stub = mock(MediaBlockingStub.class);
		this.undertest = new RpcContentServlet(this.rpcClient);

		this.req = new MockHttpServletRequest();
		this.resp = new MockHttpServletResponse();

		when(this.rpcClient.getMediaBlockingStub(LIST_ID)).thenReturn(this.stub);
		when(this.stub.withDeadlineAfter(anyLong(), any(TimeUnit.class))).thenReturn(this.stub);
		when(this.stub.withOnReadyThreshold(anyInt())).thenReturn(this.stub);
	}

	@Test
	public void itSupportsHead() throws Exception {
		when(this.stub.hasMedia(HasMediaRequest.newBuilder().setId("my-item").build())).thenReturn(HasMediaReply.newBuilder()
				.setExistence(FileExistance.EXISTS)
				.setItem(MediaItem.newBuilder()
						.setFileLength(1234567890)
						.setMimeType("video/mp4")
						.setFileModifiedMillis(1234567890000L)
						.build())
				.build());

		this.undertest.doHeadOrGet(true, this.req, this.resp, LIST_ID, "my-item");
		assertEquals(200, this.resp.getStatus());
		assertEquals("", this.resp.getOutputAsString());
		assertEquals(1234567890, this.resp.getContentLength());
		assertEquals("video/mp4", this.resp.getContentType());
		assertEquals("Fri, 13 Feb 2009 23:31:30 GMT", this.resp.getHeader("Last-Modified"));
	}

	@Test
	public void itSeres304IfNotModified() throws Exception {
		when(this.stub.hasMedia(HasMediaRequest.newBuilder().setId("my-item").build())).thenReturn(HasMediaReply.newBuilder()
				.setExistence(FileExistance.EXISTS)
				.setItem(MediaItem.newBuilder()
						.setFileModifiedMillis(1234567890000L))
				.build());

		this.req.addHeader("If-Modified-Since", "Fri, 13 Feb 2009 23:31:30 GMT");
		this.undertest.doHeadOrGet(false, this.req, this.resp, LIST_ID, "my-item");
		assertEquals(304, this.resp.getStatus());

		this.resp.reset();
		this.req.addHeader("If-Modified-Since", "Fri, 13 Feb 2009 23:31:31 GMT");
		this.undertest.doHeadOrGet(false, this.req, this.resp, LIST_ID, "my-item");
		assertEquals(304, this.resp.getStatus());
	}

	@Test
	public void itServesRequest() throws Exception {
		when(this.stub.hasMedia(HasMediaRequest.newBuilder().setId("my-item").build())).thenReturn(HasMediaReply.newBuilder()
				.setExistence(FileExistance.EXISTS)
				.setItem(MediaItem.newBuilder()
						.setFileModifiedMillis(1234567890000L))
				.build());
		when(this.stub.readMedia(ReadMediaRequest.newBuilder().setId("my-item").build())).thenReturn(List.of(
				ReadMediaReply.newBuilder()
						.setMimeType("video/whatever")
						.setTotalFileLength(10)
						.setContent(ByteString.copyFrom("0123456789", StandardCharsets.UTF_8))
						.build())
				.iterator());

		this.req.addHeader("If-Modified-Since", "Fri, 13 Feb 2009 23:31:29 GMT");

		this.undertest.doHeadOrGet(false, this.req, this.resp, LIST_ID, "my-item");
		assertEquals(200, this.resp.getStatus());
		assertEquals("0123456789", this.resp.getOutputAsString());
		assertEquals(10, this.resp.getContentLength());
		assertEquals("video/whatever", this.resp.getContentType());
		assertEquals(null, this.resp.getHeader("Accept-Ranges"));
		assertEquals(null, this.resp.getHeader("Content-Range"));
		assertEquals("Fri, 13 Feb 2009 23:31:30 GMT", this.resp.getHeader("Last-Modified"));
	}

	@Test
	public void itServesRangeRequest() throws Exception {
		this.req.addHeader("Range", "bytes=3-7");

		when(this.stub.hasMedia(HasMediaRequest.newBuilder().setId("my-item").build())).thenReturn(HasMediaReply.newBuilder()
				.setExistence(FileExistance.EXISTS)
				.setItem(MediaItem.newBuilder()
						.setFileLength(10)
						.setFileModifiedMillis(1234567890000L)
						.build())
				.build());
		when(this.stub.readMedia(ReadMediaRequest.newBuilder()
				.setId("my-item")
				.addRange(MediaToadProto.Range.newBuilder().setFirst(3).setLast(7).build())
				.build())).thenReturn(List.of(
						ReadMediaReply.newBuilder()
								.setMimeType("video/whatever")
								.setTotalFileLength(10)
								.setContent(ByteString.copyFrom("34567", StandardCharsets.UTF_8))
								.setRangeIndex(0)
								.build())
						.iterator());

		this.undertest.doHeadOrGet(false, this.req, this.resp, LIST_ID, "my-item");
		assertEquals(206, this.resp.getStatus());
		assertEquals("34567", this.resp.getOutputAsString());
		assertEquals(5, this.resp.getContentLength());
		assertEquals("bytes", this.resp.getHeader("Accept-Ranges"));
		assertEquals("bytes 3-7/10", this.resp.getHeader("Content-Range"));
		assertEquals("Fri, 13 Feb 2009 23:31:30 GMT", this.resp.getHeader("Last-Modified"));
	}

}
