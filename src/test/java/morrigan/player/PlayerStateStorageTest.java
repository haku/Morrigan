package morrigan.player;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.FileUtils;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.jupnp.support.model.Res;
import org.jupnp.support.model.item.Item;

import mediatoad.rpc.MediaToadProto;
import morrigan.config.Config;
import morrigan.dlna.extcd.ContentDirectoryDb;
import morrigan.dlna.extcd.DidlItem;
import morrigan.dlna.extcd.Metadata;
import morrigan.model.media.ListRef;
import morrigan.model.media.MediaFactory;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaItem.MediaType;
import morrigan.model.media.MediaList;
import morrigan.model.media.UrlItem;
import morrigan.rpc.client.RpcMediaItem;
import morrigan.rpc.client.RpcMediaList;
import morrigan.transcode.Transcode;

public class PlayerStateStorageTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private MediaFactory mediaFactory;
	private PlayerStateStorage undertest;

	private ListRef listRef0;
	private MediaList mediaList0;
	private ListRef listRef1;
	private MediaList mediaList1;
	private PlayItem playItem0;

	private Player player;
	private PlayerQueue queue;

	// this mix of inputs is a mess that needs cleaning up but it is good enough for now.
	@Before
	public void before() throws Exception {
		this.mediaFactory = mock(MediaFactory.class);
		final Config config = new Config(this.tmp.getRoot());
		this.undertest = new PlayerStateStorage(this.mediaFactory, null, config);

		this.listRef0 = ListRef.forLocalSearch("some-db", "t=foo OR t=bar");
		this.mediaList0 = mock(MediaList.class);
		when(this.mediaList0.makeReady()).thenReturn(true);
		when(this.mediaList0.getListRef()).thenReturn(this.listRef0);
		when(this.mediaList0.getListName()).thenReturn("list0");
		when(this.mediaFactory.getList(this.listRef0)).thenReturn(this.mediaList0);

		this.listRef1 = ListRef.forRpcNode("some-rpc-list", "some-rpc-node");
		this.mediaList1 = mock(MediaList.class);
		when(this.mediaList1.makeReady()).thenReturn(true);
		when(this.mediaList1.getListRef()).thenReturn(this.listRef1);
		when(this.mediaList1.getListName()).thenReturn("list1");

		final MediaItem mediaItem0 = mock(MediaItem.class);
		when(mediaItem0.getFilepath()).thenReturn("some-filepath");
		when(mediaItem0.getMd5()).thenReturn(BigInteger.valueOf(0x1234567890abcdefL));
		when(mediaItem0.getTitle()).thenReturn("item0");
		this.playItem0 = PlayItem.makeReady(this.mediaList0, mediaItem0);
		when(this.mediaList0.getByFile("some-filepath")).thenReturn(mediaItem0);

		final MediaItem mediaItem1 = mock(MediaItem.class);
		when(mediaItem1.getRemoteId()).thenReturn("some-remote-id");
		when(mediaItem1.hasRemoteLocation()).thenReturn(true);
		when(mediaItem1.getRemoteLocation()).thenThrow(UnsupportedOperationException.class);
		when(mediaItem1.getMd5()).thenReturn(BigInteger.valueOf(0xabcdef123456789L));
		when(mediaItem1.getTitle()).thenReturn("item1");
		when(mediaItem1.isPlayable()).thenReturn(true);

		// test with real RpcMediaItem instance.
		final MediaList rpcMediaList = mock(RpcMediaList.class);
		when(rpcMediaList.getListRef()).thenReturn(ListRef.forRpcNode("real-rpc-list", "real-rpc-node"));
		final MediaToadProto.MediaItem rpcItem = MediaToadProto.MediaItem.newBuilder()
				.setId("real-rpc-id")
				.setTitle("real rpc item")
				.build();
		final MediaItem rpcMediItem = new RpcMediaItem(rpcItem);

		// test with real DidlItem instance.
		final MediaList dlnaMediaList = mock(ContentDirectoryDb.class);
		when(dlnaMediaList.getListRef()).thenReturn(ListRef.forDlnaNode("real-dlna-list", "real-dlna-node"));
		final Item item = new Item();
		item.setTitle("real dlna item");
		item.setId("real-dlna-id");
		final Res primaryRes = new Res("type/thing", 12300L, "01:02:03", 123456L, "http://example.com/some/media");
		final MediaItem dlnaMediItem = new DidlItem(item, primaryRes, MediaType.TRACK, null, Metadata.EMPTY);

		this.player = mock(Player.class);
		this.queue = new DefaultPlayerQueue();
		when(this.player.getId()).thenReturn("playerid");
		when(this.player.getPlaybackOrder()).thenReturn(PlaybackOrder.BYLASTPLAYED);
		when(this.player.getTranscode()).thenReturn(Transcode.COMMON_AUDIO_ONLY);
		when(this.player.getQueue()).thenReturn(this.queue);
		when(this.player.getCurrentList()).thenReturn(this.mediaList0);
		when(this.player.getCurrentItem()).thenReturn(this.playItem0);

		this.queue.addToQueue(PlayItem.makeAction(PlayItemType.STOP));
		this.queue.addToQueue(PlayItem.makeReady(this.mediaList0, null));
		this.queue.addToQueue(PlayItem.makeReady(this.mediaList1, mediaItem1));
		this.queue.addToQueue(PlayItem.makeUnresolved(this.listRef1, "un path", "un id", null, "un title"));
		this.queue.addToQueue(PlayItem.makeReady(null, new UrlItem("https://example.com/path")));
		this.queue.addToQueue(PlayItem.makeReady(rpcMediaList, rpcMediItem));
		this.queue.addToQueue(PlayItem.makeReady(dlnaMediaList, dlnaMediItem));
	}

	@Test
	public void itDoesSimplePlayerAndQueue() throws Exception {
		this.undertest.writeState(this.player);

		final File f = new File(this.tmp.getRoot(), "playerstate/playerid");
		assertEquals("{\"playbackOrder\":\"BYLASTPLAYED\",\"transcode\":\"COMMON_AUDIO_ONLY\",\"positionMillis\":0,\"isPlaying\":false,"
				+ "\"listRef\":\"LOCAL:l\\u003dsome-db\\u0026s\\u003dt%3Dfoo+OR+t%3Dbar\","
				+ "\"item\":{"
				+ "\"listRef\":\"LOCAL:l\\u003dsome-db\\u0026s\\u003dt%3Dfoo+OR+t%3Dbar\",\"filepath\":\"some-filepath\",\"md5\":\"1234567890abcdef\",\"title\":\"item0\""
				+ "},"
				+ "\"queue\":["
				+ "{\"listRef\":\"STOP\"},"
				+ "{\"listRef\":\"LOCAL:l\\u003dsome-db\\u0026s\\u003dt%3Dfoo+OR+t%3Dbar\",\"md5\":\"0\",\"title\":\"list0\"},"
				+ "{\"listRef\":\"RPC:l\\u003dsome-rpc-list\\u0026n\\u003dsome-rpc-node\",\"remoteId\":\"some-remote-id\",\"md5\":\"abcdef123456789\",\"title\":\"item1\"},"
				+ "{\"listRef\":\"RPC:l\\u003dsome-rpc-list\\u0026n\\u003dsome-rpc-node\",\"filepath\":\"un path\",\"remoteId\":\"un id\",\"md5\":\"0\",\"title\":\"Unresolved: un title\"},"
				+ "{\"remoteLocation\":\"https://example.com/path\",\"md5\":\"0\",\"title\":\"https://example.com/path\"},"
				+ "{\"listRef\":\"RPC:l\\u003dreal-rpc-list\\u0026n\\u003dreal-rpc-node\",\"remoteId\":\"real-rpc-id\",\"md5\":\"0\",\"title\":\"real rpc item\"},"
				+ "{\"listRef\":\"DLNA:l\\u003dreal-dlna-list\\u0026n\\u003dreal-dlna-node\",\"remoteId\":\"real-dlna-id\",\"md5\":\"0\",\"title\":\"real dlna item\"}"
				+ "]}",
				FileUtils.readFileToString(f, StandardCharsets.UTF_8));

		final Player newPlayer = mock(Player.class);
		when(newPlayer.getId()).thenReturn("playerid");
		when(newPlayer.getQueue()).thenReturn(new DefaultPlayerQueue());
		this.undertest.readState(newPlayer);

		verify(newPlayer).setPlaybackOrder(PlaybackOrder.BYLASTPLAYED);
		verify(newPlayer).setTranscode(Transcode.COMMON_AUDIO_ONLY);
		verify(newPlayer).setCurrentList(this.mediaList0);
		verify(newPlayer).setCurrentItem(this.playItem0);

		final PlayItem q0 = PlayItem.makeAction(PlayItemType.STOP);
		q0.setId(0);
		final PlayItem q1 = PlayItem.makeReady(this.mediaList0, null);
		q1.setId(1);
		final PlayItem q2 = PlayItem.makeUnresolved(this.listRef1, null, "some-remote-id", BigInteger.valueOf(0xabcdef123456789L), "item1");
		q2.setId(2);
		final PlayItem q3 = PlayItem.makeUnresolved(this.listRef1, "un path", "un id", null, "Unresolved: un title");
		q3.setId(3);
		final PlayItem q4 = PlayItem.makeReady(null, new UrlItem("https://example.com/path"));
		q4.setId(4);
		final PlayItem q5 = PlayItem.makeUnresolved(ListRef.forRpcNode("real-rpc-list", "real-rpc-node"), null, "real-rpc-id", null, "real rpc item");
		q5.setId(5);
		final PlayItem q6 = PlayItem.makeUnresolved(ListRef.forDlnaNode("real-dlna-list", "real-dlna-node"), null, "real-dlna-id", null, "real dlna item");
		q6.setId(6);
		assertThat(newPlayer.getQueue().getQueueList(), contains(q0, q1, q2, q3, q4, q5, q6));
	}

}
