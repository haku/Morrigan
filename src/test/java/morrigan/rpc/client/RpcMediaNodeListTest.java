package morrigan.rpc.client;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.Before;
import org.junit.Test;

import faecommon.mediatoadclient.RemoteInstance;
import faecommon.mediatoadclient.RpcClient;
import mediatoad.rpc.MediaGrpc.MediaBlockingStub;
import mediatoad.rpc.MediaToadProto;
import mediatoad.rpc.MediaToadProto.ListNodeReply;
import mediatoad.rpc.MediaToadProto.ListNodeRequest;
import mediatoad.rpc.MediaToadProto.MediaTag;
import morrigan.model.media.ListRef;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaNode;
import morrigan.player.PlaybackOrder;

public class RpcMediaNodeListTest {

	private MediaBlockingStub blockingStub;
	private RpcItemCache itemCache;
	private SupportedChooseMethods supportedChooseMethods;
	private RpcMediaNodeList undertest;

	@Before
	public void before() throws Exception {
		final ListRef ref = ListRef.forRpcNode("target", "nodeid");
		final RemoteInstance ri = mock(RemoteInstance.class);
		final RpcClient rpcClient = mock(RpcClient.class);
		this.itemCache = new RpcItemCache();
		this.supportedChooseMethods = mock();
		this.blockingStub = mock(MediaBlockingStub.class);
		when(ri.getLocalIdentifier()).thenReturn("target");
		when(rpcClient.getMediaBlockingStub("target")).thenReturn(this.blockingStub);
		this.undertest = new RpcMediaNodeList(ref, "title", ri, rpcClient, this.itemCache, null, this.supportedChooseMethods);
	}

	@Test
	public void itImplementsEquals() throws Exception {
		final RpcMediaNodeList other = new RpcMediaNodeList(this.undertest.getListRef(), "whatever", mock(), mock(), null, null, this.supportedChooseMethods);
		assertEquals(other, this.undertest);
	}

	@Test
	public void itHasNodeTitle() throws Exception {
		assertEquals("title", this.undertest.getListName());
	}

	@Test
	public void itDoesListThings() throws Exception {
		final MediaToadProto.MediaNode pn1 = MediaToadProto.MediaNode.newBuilder().setId("n1").build();
		final MediaToadProto.MediaNode pn2 = MediaToadProto.MediaNode.newBuilder().setId("n2").build();
		final MediaToadProto.MediaItem pi1 = MediaToadProto.MediaItem.newBuilder().setId("item 1").setMimeType("audio/mp4").build();
		when(this.blockingStub.listNode(any(ListNodeRequest.class))).thenReturn(ListNodeReply.newBuilder()
				.addChild(pn1).addChild(pn2).addItem(pi1).build());

		this.undertest.read();
		final MediaNode n0 = (MediaNode) this.undertest.get(0);
		final MediaNode n1 = (MediaNode) this.undertest.get(1);
		final MediaItem i0 = (MediaItem) this.undertest.get(2);

		assertEquals(3, this.undertest.size());
		assertEquals(pn1.getId(), n0.getId());
		assertEquals(pn2.getId(), n1.getId());
		assertEquals(pi1.getId(), i0.getId());

		assertEquals(0, this.undertest.indexOf(n0));
		assertEquals(1, this.undertest.indexOf(n1));
		assertEquals(2, this.undertest.indexOf(i0));
		assertEquals(-1, this.undertest.indexOf(new Object()));

		assertEquals(List.of(n0, n1), this.undertest.getSubNodes());
	}

	@Test
	public void itReportsSupportedChooseMethods() throws Exception {
		when(this.supportedChooseMethods.get()).thenReturn(List.of(PlaybackOrder.BYLASTPLAYED));
		assertThat(this.undertest.getSupportedChooseMethods(), contains(PlaybackOrder.BYLASTPLAYED, PlaybackOrder.SEQUENTIAL));
	}

	@Test
	public void itChoosedTheNextTrackInSequentialMode() throws Exception {
		final MediaToadProto.MediaItem i1 = MediaToadProto.MediaItem.newBuilder().setId("item 1").setMimeType("audio/mp4").build();
		final MediaToadProto.MediaItem i2 = MediaToadProto.MediaItem.newBuilder().setId("item 2").setMimeType("audio/mp4").build();
		final MediaToadProto.MediaItem i3 = MediaToadProto.MediaItem.newBuilder().setId("item 3").setMimeType("audio/mp4").build();
		when(this.blockingStub.listNode(any(ListNodeRequest.class))).thenReturn(ListNodeReply.newBuilder()
				.addItem(i1).addItem(i2).addItem(i3).build());

		final MediaItem prevItem = mock(MediaItem.class);
		when(prevItem.getRemoteId()).thenReturn(i2.getId());
		assertEquals(i3.getId(), this.undertest.chooseItem(PlaybackOrder.SEQUENTIAL, prevItem).getRemoteId());

		when(prevItem.getRemoteId()).thenReturn(i3.getId());
		assertEquals(i1.getId(), this.undertest.chooseItem(PlaybackOrder.SEQUENTIAL, prevItem).getRemoteId());

		assertEquals(i1.getId(), this.undertest.chooseItem(PlaybackOrder.SEQUENTIAL, null).getRemoteId());
	}

	@Test
	public void itAddsTag() throws Exception {
		final MediaToadProto.MediaItem i1 = MediaToadProto.MediaItem.newBuilder().setId("item 1").setMimeType("audio/mp4").build();
		when(this.blockingStub.listNode(any(ListNodeRequest.class))).thenReturn(ListNodeReply.newBuilder()
				.addItem(i1).build());
		this.undertest.read();
		final MediaItem item = (MediaItem) this.undertest.get(0);

		this.undertest.addTag(item, "new tag");
		final MediaItem newItem = (MediaItem) this.undertest.get(0);
		assertEquals("new tag", newItem.getTags().get(0).getTag());
		assertEquals(newItem.getTags(), this.itemCache.getForId("item 1").getTags());
	}

	@Test
	public void itRemovesTag() throws Exception {
		final MediaToadProto.MediaItem i1 = MediaToadProto.MediaItem.newBuilder()
				.setId("item 1")
				.setMimeType("audio/mp4")
				.addTag(MediaTag.newBuilder().setTag("the tag").setModifiedMillis(1234567890L).build())
				.addTag(MediaTag.newBuilder().setTag("the other tag").build())
				.build();
		when(this.blockingStub.listNode(any(ListNodeRequest.class))).thenReturn(ListNodeReply.newBuilder()
				.addItem(i1).build());
		this.undertest.read();
		final MediaItem item = (MediaItem) this.undertest.get(0);

		this.undertest.removeTag(item, item.getTags().get(0));
		final MediaItem newItem = (MediaItem) this.undertest.get(0);
		assertThat(newItem.getTags(), hasSize(1));
		assertEquals("the other tag", newItem.getTags().get(0).getTag());
		assertEquals(newItem.getTags(), this.itemCache.getForId("item 1").getTags());
	}

	@Test
	public void itSetsItemEnabled() throws Exception {
		final MediaToadProto.MediaItem i1 = MediaToadProto.MediaItem.newBuilder().setId("item 1").setMimeType("audio/mp4").build();
		when(this.blockingStub.listNode(any(ListNodeRequest.class))).thenReturn(ListNodeReply.newBuilder()
				.addItem(i1).build());
		this.undertest.read();
		final MediaItem item = (MediaItem) this.undertest.get(0);
		assertEquals(true, item.isEnabled());
		assertEquals(true, this.itemCache.getForId("item 1").isEnabled());

		this.undertest.setItemEnabled(item, false);
		final MediaItem newItem1 = (MediaItem) this.undertest.get(0);
		assertEquals(false, newItem1.isEnabled());
		assertEquals(false, this.itemCache.getForId("item 1").isEnabled());

		this.undertest.setItemEnabled(newItem1, true);
		final MediaItem newItem2 = (MediaItem) this.undertest.get(0);
		assertEquals(true, newItem2.isEnabled());
		assertEquals(true, this.itemCache.getForId("item 1").isEnabled());
	}

}
