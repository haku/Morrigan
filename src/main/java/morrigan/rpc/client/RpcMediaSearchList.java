package morrigan.rpc.client;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import faecommon.mediatoadclient.RemoteInstance;
import faecommon.mediatoadclient.RpcClient;
import io.grpc.StatusRuntimeException;
import mediatoad.rpc.MediaToadProto.AboutReply;
import mediatoad.rpc.MediaToadProto.AboutRequest;
import mediatoad.rpc.MediaToadProto.SortField;
import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.AbstractItem;
import morrigan.model.media.ListRef;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaItem.MediaType;
import morrigan.model.media.SortColumn;
import morrigan.model.media.SortColumn.SortDirection;
import morrigan.player.PlaybackOrder;

public class RpcMediaSearchList extends RpcMediaList {

	private static final int MAX_VIEW_SIZE = 10000;  // this is just a guess.

	private volatile SortColumn sortColumn = null;
	private volatile SortDirection sortDirection = SortDirection.ASC;
	private volatile List<SortColumn> supportSortColumns = null;

	public RpcMediaSearchList(
			final ListRef listRef,
			final RemoteInstance ri,
			final RpcClient rpcClient,
			final RpcItemCache itemCache,
			final RpcContentServlet rpcContentServer,
			final SupportedChooseMethods supportedChooseMethods) {
		super(listRef, ri, rpcClient, itemCache, rpcContentServer, supportedChooseMethods);
	}

	@Override
	public String getListName() {
		return super.getListName() + "{" + this.listRef.getSearch() + "}";
	}

	@Override
	public boolean canSort() {
		return true;
	}
	@Override
	public List<SortColumn> getSuportedSortColumns() throws MorriganException {
		if (this.supportSortColumns != null) return this.supportSortColumns;

		final AboutReply about;
		try {
			about = blockingStub().about(AboutRequest.newBuilder().build());
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("about() RPC failed: " + e.toString(), e);
		}

		final List<SortColumn> ret = new ArrayList<>();
		for (final SortField sf : about.getSupportedSortFieldList()) {
			final SortColumn sc = EnumMapper.SORT_RPC_TO_MN.get(sf);
			if (sc != null) ret.add(sc);
		}
		if (ret.size() < 1) ret.add(SortColumn.UNSPECIFIED);
		this.supportSortColumns = ret;
		return ret;
	}
	@Override
	public void setSort(final SortColumn column, final SortDirection direction) throws MorriganException {
		this.sortColumn = column;
		this.sortDirection = direction;
	}
	@Override
	public SortColumn getSortColumn() {
		if (this.sortColumn == null) {
			try {
				this.sortColumn = getSuportedSortColumns().get(0);
			}
			catch (final MorriganException e) {
				return SortColumn.UNSPECIFIED;
			}
		}

		return this.sortColumn;
	}
	@Override
	public SortDirection getSortDirection() {
		return this.sortDirection;
	}

	@Override
	public void forceRead() throws MorriganException {
		final long start = System.nanoTime();
		final List<MediaItem> items = search(MediaType.TRACK, this.listRef.getSearch(), MAX_VIEW_SIZE,
				new SortColumn[] { getSortColumn() },
				new SortDirection[] { this.sortDirection },
				false);
		setMediaItems(items, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
		super.forceRead();
	}

	@Override
	public int size() {
		return this.mediaItemIds.size();
	}

	@Override
	public AbstractItem get(final int index) {
		return this.itemCache.getForId(this.mediaItemIds.get(index));
	}

	@Override
	public int indexOf(final Object o) {
		if (!(o instanceof MediaItem)) return -1;
		final MediaItem mi = (MediaItem) o;
		return this.mediaItemIds.indexOf(mi.getRemoteId());
	}

	@Override
	public PlaybackOrder getDefaultChooseMethod() {
		return PlaybackOrder.RANDOM;
	}

	@Override
	public MediaItem chooseItem(final PlaybackOrder order, final MediaItem previousItem) throws MorriganException {
		return chooseMediaRpc(addAudioOrVideoFilter(this.listRef.getSearch()), null, order, previousItem);
	}

}
