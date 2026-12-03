package morrigan.rpc.client;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import faecommon.mediatoadclient.RemoteInstance;
import faecommon.mediatoadclient.RpcClient;
import io.grpc.StatusRuntimeException;
import mediatoad.rpc.MediaToadProto.AboutReply;
import mediatoad.rpc.MediaToadProto.AboutRequest;
import mediatoad.rpc.MediaToadProto.ChooseMediaReply;
import mediatoad.rpc.MediaToadProto.ChooseMediaRequest;
import mediatoad.rpc.MediaToadProto.ChooseMethod;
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
	private volatile List<PlaybackOrder> supportChooseMethods = null;

	public RpcMediaSearchList(
			final ListRef listRef,
			final RemoteInstance ri,
			final RpcClient rpcClient,
			final RpcItemCache itemCache,
			final RpcContentServlet rpcContentServer) {
		super(listRef, ri, rpcClient, itemCache, rpcContentServer);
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
	public List<PlaybackOrder> getSupportedChooseMethods() throws MorriganException {
		if (this.supportChooseMethods != null) return this.supportChooseMethods;

		final AboutReply about;
		try {
			about = blockingStub().about(AboutRequest.newBuilder().build());
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("about() RPC failed: " + e.toString(), e);
		}

		final List<PlaybackOrder> ret = new ArrayList<>();
		for (final ChooseMethod cm : about.getSupportedChooseMethodList()) {
			final PlaybackOrder po = EnumMapper.ORDER_RPC_TO_MN.get(cm);
			if (po != null) ret.add(po);
		}
		if (ret.size() < 1) ret.add(PlaybackOrder.UNSPECIFIED);
		this.supportChooseMethods = ret;
		return ret;
	}

	@Override
	public PlaybackOrder getDefaultChooseMethod() {
		return PlaybackOrder.RANDOM;
	}

	@Override
	public MediaItem chooseItem(final PlaybackOrder order, final MediaItem previousItem) throws MorriganException {
		final String query = addAudioOrVideoFilter(this.listRef.getSearch());
		final ChooseMediaRequest.Builder req = ChooseMediaRequest.newBuilder()
				.setQuery(query)
				.setCount(1);
		if (this.ri.getCollectionName() != null) req.setCollectionName(this.ri.getCollectionName());

		final ChooseMethod cm = EnumMapper.ORDER_MN_TO_RPC.get(order);
		if (cm == null) throw new IllegalArgumentException("Unsupported method: " + order);
		req.setMethod(cm);

		try {
			final ChooseMediaReply resp = blockingStub().chooseMedia(req.build());
			if (resp.getItemCount() < 1) return null;
			return makeItem(resp.getItem(0));
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("chooseMedia() RPC failed: " + e.toString(), e);
		}
	}

}
