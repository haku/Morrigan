package morrigan.rpc.client;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.Before;
import org.junit.Test;

import faecommon.mediatoadclient.RemoteInstance;
import faecommon.mediatoadclient.RpcClient;
import mediatoad.rpc.MediaGrpc.MediaBlockingStub;
import mediatoad.rpc.MediaToadProto;
import mediatoad.rpc.MediaToadProto.AboutReply;
import mediatoad.rpc.MediaToadProto.AboutRequest;
import mediatoad.rpc.MediaToadProto.ChooseMediaReply;
import mediatoad.rpc.MediaToadProto.ChooseMediaRequest;
import mediatoad.rpc.MediaToadProto.ChooseMethod;
import mediatoad.rpc.MediaToadProto.SearchReply;
import mediatoad.rpc.MediaToadProto.SearchRequest;
import mediatoad.rpc.MediaToadProto.SortField;
import morrigan.model.media.ListRef;
import morrigan.model.media.MediaItem;
import morrigan.model.media.SortColumn;
import morrigan.player.PlaybackOrder;

public class RpcMediaSearchListTest {

	private MediaBlockingStub blockingStub;
	private RpcMediaSearchList undertest;

	@Before
	public void before() throws Exception {
		final ListRef ref = ListRef.forRpcSearch("target", "my search");
		final RemoteInstance ri = mock(RemoteInstance.class);
		final RpcClient rpcClient = mock(RpcClient.class);
		final RpcItemCache itemCache = new RpcItemCache();
		final RpcContentServlet contentServer = mock(RpcContentServlet.class);
		this.blockingStub = mock(MediaBlockingStub.class);
		when(ri.getLocalIdentifier()).thenReturn("target");
		when(rpcClient.getMediaBlockingStub("target")).thenReturn(this.blockingStub);
		this.undertest = new RpcMediaSearchList(ref, ri, rpcClient, itemCache, contentServer, null);
	}

	@Test
	public void itImplementsEquals() throws Exception {
		final RpcMediaSearchList other = new RpcMediaSearchList(this.undertest.getListRef(), mock(), mock(), null, null, null);
		assertEquals(other, this.undertest);
	}

	@Test
	public void itCachesSupportedSortOrders() throws Exception {
		when(this.blockingStub.about(any(AboutRequest.class))).thenReturn(AboutReply.newBuilder()
				.addSupportedSortField(SortField.FILE_PATH)
				.addSupportedSortField(SortField.DATE_ADDED)
				.build());
		final List<SortColumn> actual = this.undertest.getSuportedSortColumns();
		assertThat(actual, contains(SortColumn.FILE_PATH, SortColumn.DATE_ADDED));

		this.undertest.getSuportedSortColumns();
		verify(this.blockingStub, times(1)).about(any(AboutRequest.class));
	}

	@Test
	public void itDefaultsToUnspecifiedSortOrder() throws Exception {
		when(this.blockingStub.about(any(AboutRequest.class))).thenReturn(AboutReply.newBuilder().build());
		when(this.blockingStub.search(any(SearchRequest.class))).thenReturn(SearchReply.newBuilder().build());
		this.undertest.search(null, "my search", 100);
		verify(this.blockingStub).search(SearchRequest.newBuilder()
				.setQuery("(type=audio OR type=video) AND ( my search )")
				.setMaxResults(100)
				.build());

		final List<SortColumn> actual = this.undertest.getSuportedSortColumns();
		assertThat(actual, contains(SortColumn.UNSPECIFIED));
	}

	@Test
	public void itCloosesMedia() throws Exception {
		final MediaToadProto.MediaItem item = MediaToadProto.MediaItem.newBuilder().setId("foo").build();
		when(this.blockingStub.chooseMedia(isA(ChooseMediaRequest.class))).thenReturn(ChooseMediaReply.newBuilder()
				.addItem(item)
				.build());

		final MediaItem actual = this.undertest.chooseItem(PlaybackOrder.BYSTARTCOUNT_EXP, null);

		verify(this.blockingStub).chooseMedia(ChooseMediaRequest.newBuilder()
				.setQuery("(type=audio OR type=video) AND ( my search )")
				.setMethod(ChooseMethod.LESS_PLAYED_2)
				.setCount(1)
				.build());
		assertEquals("foo", actual.getRemoteId());
	}

}
