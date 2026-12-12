package morrigan.rpc.client;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import faecommon.mediatoadclient.RemoteInstance;
import faecommon.mediatoadclient.RpcClient;
import io.grpc.ConnectivityState;
import io.grpc.StatusRuntimeException;
import mediatoad.rpc.MediaGrpc.MediaBlockingStub;
import mediatoad.rpc.MediaToadProto;
import mediatoad.rpc.MediaToadProto.ChooseMediaReply;
import mediatoad.rpc.MediaToadProto.ChooseMediaRequest;
import mediatoad.rpc.MediaToadProto.ChooseMethod;
import mediatoad.rpc.MediaToadProto.ExcludedChange;
import mediatoad.rpc.MediaToadProto.HasMediaReply;
import mediatoad.rpc.MediaToadProto.HasMediaRequest;
import mediatoad.rpc.MediaToadProto.IsReadyReply;
import mediatoad.rpc.MediaToadProto.IsReadyRequest;
import mediatoad.rpc.MediaToadProto.ListAlbumsReply;
import mediatoad.rpc.MediaToadProto.ListAlbumsRequest;
import mediatoad.rpc.MediaToadProto.ListNodeReply;
import mediatoad.rpc.MediaToadProto.ListNodeRequest;
import mediatoad.rpc.MediaToadProto.ReadMediaReply;
import mediatoad.rpc.MediaToadProto.ReadMediaRequest;
import mediatoad.rpc.MediaToadProto.RecordPlaybackRequest;
import mediatoad.rpc.MediaToadProto.SearchReply;
import mediatoad.rpc.MediaToadProto.SearchRequest;
import mediatoad.rpc.MediaToadProto.SearchTagsReply;
import mediatoad.rpc.MediaToadProto.SearchTagsRequest;
import mediatoad.rpc.MediaToadProto.SortBy;
import mediatoad.rpc.MediaToadProto.SortField;
import mediatoad.rpc.MediaToadProto.TagAction;
import mediatoad.rpc.MediaToadProto.TagChange;
import mediatoad.rpc.MediaToadProto.TagSearchMode;
import mediatoad.rpc.MediaToadProto.TopTagsReply;
import mediatoad.rpc.MediaToadProto.TopTagsRequest;
import mediatoad.rpc.MediaToadProto.UpdateExcludedRequest;
import mediatoad.rpc.MediaToadProto.UpdateTagsRequest;
import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.EphemeralMediaList;
import morrigan.model.media.FileExistance;
import morrigan.model.media.ListRef;
import morrigan.model.media.MatchMode;
import morrigan.model.media.MediaAlbum;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaItem.MediaType;
import morrigan.model.media.MediaList;
import morrigan.model.media.MediaTag;
import morrigan.model.media.SortColumn;
import morrigan.model.media.SortColumn.SortDirection;
import morrigan.model.media.TagAndCount;
import morrigan.model.media.internal.MediaAlbumImpl;
import morrigan.player.PlaybackOrder;
import morrigan.player.contentproxy.ContentProxy;
import morrigan.sqlitewrapper.DbException;

public abstract class RpcMediaList extends EphemeralMediaList {

	private static final Logger LOG = LoggerFactory.getLogger(RpcMediaList.class);

	protected final ListRef listRef;
	protected final RemoteInstance ri;
	protected final RpcItemCache itemCache;
	protected final SupportedChooseMethods supportedChooseMethods;
	private final RpcClient rpcClient;
	private final RpcContentServlet rpcContentServer;

	protected volatile List<String> mediaItemIds = Collections.emptyList();
	private volatile boolean neverRead = true;
	private volatile long durationOfLastRead = -1;

	public RpcMediaList(
			final ListRef listRef,
			final RemoteInstance ri,
			final RpcClient rpcClient,
			final RpcItemCache itemCache,
			final RpcContentServlet rpcContentServer,
			final SupportedChooseMethods supportedChooseMethods) {
		this.listRef = listRef;
		this.ri = ri;
		this.rpcClient = rpcClient;
		this.itemCache = itemCache;
		this.rpcContentServer = rpcContentServer;
		this.supportedChooseMethods = supportedChooseMethods != null
				? supportedChooseMethods
				: new SupportedChooseMethods(blockingStub());
	}

	@Override
	public ListRef getListRef() {
		return this.listRef;
	}

	@Override
	public boolean equals(final Object obj) {
		if (obj == null) return false;
		if (this == obj) return true;
		if (!(obj instanceof RpcMediaList)) return false;
		final RpcMediaList that = (RpcMediaList) obj;
		return Objects.equals(this.listRef, that.listRef);
	}

	@Override
	public int hashCode() {
		return this.listRef.hashCode();
	}

	@Override
	public String getListName() {
		return this.ri.getLocalIdentifier();
	}

	@Override
	public String toString() {
		return String.format("%s{%s, %s}", getClass().getSimpleName(), this.listRef, getListName());
	}

	@Override
	public UUID getUuid() {
		return UUID.nameUUIDFromBytes(this.ri.getLocalIdentifier().getBytes(StandardCharsets.UTF_8));
	}

	@Override
	public boolean makeReady() {
		final ConnectivityState state = this.rpcClient.makeChannelReady(this.ri);
		if (state != ConnectivityState.READY && state != ConnectivityState.IDLE) {
			LOG.info("Channel to {} is not ready: {}", this.ri, state);
			return false;
		}

		try {
			final IsReadyReply resp = blockingStub().isReady(IsReadyRequest.newBuilder().build());
			return resp.getStartupComplete();
		}
		catch (final StatusRuntimeException e) {
			LOG.info("IsReady() to {} status: {}", this.ri, e.getStatus());
			return false;
		}
	}

	@Override
	public MediaList makeNode(final String nodeId, final String title) throws MorriganException {
		final ListRef ref = ListRef.forRpcNode(this.listRef.getListId(), nodeId);
		return new RpcMediaNodeList(ref, title, this.ri, this.rpcClient, this.itemCache, this.rpcContentServer, this.supportedChooseMethods);
	}

	@Override
	public boolean canMakeView() {
		return true;
	}

	@Override
	public MediaList makeView(final String filter) throws MorriganException {
		final ListRef ref = ListRef.forRpcSearch(this.listRef.getListId(), filter);
		return new RpcMediaSearchList(ref, this.ri, this.rpcClient, this.itemCache, this.rpcContentServer, this.supportedChooseMethods);
	}

	protected MediaBlockingStub blockingStub() {
		return this.rpcClient.getMediaBlockingStub(this.ri.getLocalIdentifier());
	}

	@Override
	public void read() throws MorriganException {
		if (this.neverRead) forceRead();
	}

	@Override
	public void forceRead() throws MorriganException {
		this.neverRead = false;
	}

	protected void setMediaItems(final List<MediaItem> items, final long durationOfLastRead) {
		this.mediaItemIds = items.stream().map(i -> i.getRemoteId()).collect(Collectors.toList());
		this.durationOfLastRead = durationOfLastRead;
	}

	@Override
	public List<MediaItem> getMediaItems() {
		return this.itemCache.getForIds(this.mediaItemIds);
	}

	@Override
	public long getDurationOfLastRead() {
		return this.durationOfLastRead;
	}

	@Override
	public FileExistance hasFile(final String identifer) throws MorriganException {
		// TODO is it worth caching misses?
		if (this.itemCache.getIfFresh(identifer) != null) return FileExistance.EXISTS;
		try {
			final HasMediaReply ret = blockingStub().hasMedia(HasMediaRequest.newBuilder().setId(identifer).build());
			return convertExistance(ret.getExistence());
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("hasMedia() RPC failed: " + e.toString(), e);
		}
	}

	@Override
	public MediaItem getByFile(final String identifer) throws MorriganException {
		final MediaItem freshCache = this.itemCache.getIfFresh(identifer);
		if (freshCache != null) return freshCache;
		try {
			final HasMediaReply ret = blockingStub().hasMedia(HasMediaRequest.newBuilder().setId(identifer).build());
			if (ret.getExistence() != MediaToadProto.FileExistance.EXISTS) return null;
			return makeItem(ret.getItem());
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("hasMedia() RPC failed: " + e.toString(), e);
		}
	}

	protected MediaItem makeItem(final MediaToadProto.MediaItem item) {
		final RpcMediaItem mi = new RpcMediaItem(item);
		this.itemCache.put(mi);
		return mi;
	}

	protected List<MediaItem> makePlayableItems(final List<MediaToadProto.MediaItem> items) {
		// might be more efficient to do this filtering server side but currently no api for that.
		return items.stream()
				.filter(i -> i.getMimeType().startsWith("audio/") || i.getMimeType().startsWith("video/"))
				.map(i -> makeItem(i))
				.toList();
	}

	protected ListNodeReply listNodeRpc(final String nodeId) throws MorriganException {
		try {
			final ListNodeRequest.Builder req = ListNodeRequest.newBuilder().setNodeId(nodeId);
			if (this.ri.getCollectionName() != null) req.setCollectionName(this.ri.getCollectionName());
			return blockingStub().listNode(req.build());
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("listNode() RPC failed: " + e.toString(), e);
		}
	}

	protected MediaItem chooseMediaRpc(final String query, final String nodeId, final PlaybackOrder order, final MediaItem previousItem) throws MorriganException {
		final ChooseMediaRequest.Builder req = ChooseMediaRequest.newBuilder()
				.setQuery(query)
				.setCount(1);
		if (nodeId != null) req.setNodeId(nodeId);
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

	@Override
	public List<PlaybackOrder> getSupportedChooseMethods() throws MorriganException {
		return this.supportedChooseMethods.get();
	}

	@Override
	public String prepairRemoteLocation(final MediaItem item, final ContentProxy contentProxy) {
		return contentProxy.makeUri(this.rpcContentServer, this.ri.getLocalIdentifier(), item.getRemoteId());
	}

	@Override
	public Collection<MediaAlbum> getAlbums() throws MorriganException {
		final ListAlbumsReply resp;
		try {
			resp = blockingStub().listAlbums(ListAlbumsRequest.newBuilder().build());
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("listAlbums() RPC failed: " + e.toString(), e);
		}

		return resp.getAlbumList().stream()
				.map(a -> {
					final MediaItem art = a.hasArt() ? makeItem(a.getArt()) : null;
					return (MediaAlbum) new MediaAlbumImpl(a.getNodeId(), a.getTitle(), a.getAudioItemCount() + a.getVideoItemCount(), art);
				})
				.toList();
	}

	@Override
	public MediaAlbum getAlbumById(final String id) throws MorriganException {
		final ListNodeReply resp = listNodeRpc(id);
		final MediaToadProto.MediaNode n = resp.getNode();
		return new MediaAlbumImpl(n.getId(), n.getTitle(), resp.getItemCount(), makeItem(n.getArt()));  // FIXME this is technically the wrong item count.
	}

	@Override
	public Collection<MediaItem> getAlbumItems(final MediaType mediaType, final MediaAlbum album) throws MorriganException {
		final ListNodeReply resp = listNodeRpc(album.getId());
		return makePlayableItems(resp.getItemList());
	}

	@Override
	public MediaItem findCoverArt(final MediaItem item) throws MorriganException {
		final MediaToadProto.MediaItem rpcItem = ((RpcMediaItem) item).getRpcItem();
		if (!rpcItem.hasArt()) return null;
		return makeItem(rpcItem.getArt());
	}

	@Override
	public MediaItem findAlbumCoverArt(final MediaAlbum album) throws MorriganException {
		return album.getArt();
	}

	@Override
	public void serveItemHttp(final MediaItem item, final HttpServletRequest req, final HttpServletResponse resp) throws IOException {
		RpcContentServlet.serveItemHttp(blockingStub(), item.getId(), req, resp);
	}

	@Override
	public void copyItemToOutputStream(final MediaItem item, final OutputStream os) throws IOException {
		final Iterator<ReadMediaReply> replies = blockingStub().readMedia(ReadMediaRequest.newBuilder().setId(item.getId()).build());
		while (replies.hasNext()) replies.next().getContent().writeTo(os);
	}

	protected String addAudioOrVideoFilter(final String term) {
		String ret = "(type=audio OR type=video)";
		if (StringUtils.isNotBlank(term)) ret += String.format(" AND ( %s )", term);
		return ret;
	}

	@Override
	public List<MediaItem> search(
			final MediaType mediaType,
			final String term,
			final int maxResults,
			final SortColumn[] sortColumns,
			final SortDirection[] sortDirections,
			final boolean includeDisabled) throws MorriganException {
		if (sortColumns == null ^ sortDirections == null) throw new IllegalArgumentException("Must specify both or neith of sort and direction.");
		if (sortColumns != null && sortDirections != null && sortColumns.length != sortDirections.length) throw new IllegalArgumentException("Sorts and directions must be same length.");

		final String modTerm = addAudioOrVideoFilter(term);
		final SearchRequest.Builder req = SearchRequest.newBuilder()
				.setQuery(modTerm)
				.setMaxResults(maxResults);
		if (this.ri.getCollectionName() != null) req.setCollectionName(this.ri.getCollectionName());

		if (sortColumns != null) {
			for (int i = 0; i < sortColumns.length; i++) {
				final MediaToadProto.SortDirection dir = direction(sortDirections[i]);
				final SortField sf = EnumMapper.SORT_MN_TO_RPC.get(sortColumns[i]);
				if (sf == null) throw new DbException("Unsupported sort column: " + sortColumns[i]);
				req.addSortBy(SortBy.newBuilder().setSortField(sf).setDirection(dir).build());
			}
		}

		final SearchReply resp;
		try {
			resp = blockingStub().search(req.build());
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("search() RPC failed: " + e.toString(), e);
		}

		final List<MediaItem> items = new ArrayList<>(resp.getResultList().size());
		for (final MediaToadProto.MediaItem i : resp.getResultList()) {
			items.add(makeItem(i));
		}
		return items;
	}

	private static MediaToadProto.SortDirection direction(final SortDirection dir) {
		switch (dir) {
		case ASC:
			return MediaToadProto.SortDirection.ASC;
		case DESC:
			return MediaToadProto.SortDirection.DESC;
		default:
			throw new IllegalArgumentException();
		}
	}

	private static FileExistance convertExistance(final mediatoad.rpc.MediaToadProto.FileExistance existance) {
		switch (existance) {
		case EXISTS:
			return FileExistance.EXISTS;
		case MISSING:
			return FileExistance.MISSING;
		case UNKNOWN:
		case UNRECOGNIZED:
		default:
			return FileExistance.UNKNOWN;
		}
	}

	@Override
	public void addTag(final MediaItem item, final String tag) throws MorriganException {
		try {
			final MediaToadProto.MediaTag protoTag = MediaToadProto.MediaTag.newBuilder()
					.setTag(tag)
					.build();
			blockingStub().updateTags(UpdateTagsRequest.newBuilder()
					.addChange(TagChange.newBuilder()
							.setId(item.getRemoteId())
							.setAction(TagAction.ADD)
							.addTag(protoTag)
							.build())
					.build());

			this.itemCache.modifyEntry(item, i -> i.withTag(new RpcTag(protoTag)));
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("updateTags() RPC failed: " + e.toString(), e);
		}
	}

	@Override
	public void removeTag (final MediaItem item, final MediaTag tag) throws MorriganException {
		try {
			final MediaToadProto.MediaTag protoTag = ((RpcTag) tag).getProtoTag();
			blockingStub().updateTags(UpdateTagsRequest.newBuilder()
					.addChange(TagChange.newBuilder()
							.setId(item.getRemoteId())
							.setAction(TagAction.REMOVE)
							.addTag(protoTag)
							.build())
					.build());

			this.itemCache.modifyEntry(item, i -> i.withoutTag(tag));
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("updateTags() RPC failed: " + e.toString(), e);
		}
	}

	@Override
	public List<MediaTag> getTagsIncludingDeleted(final MediaItem item) throws MorriganException {
		// MediaToad RPC does not expose deleted tags.
		return item.getTags();
	}

	@Override
	public List<TagAndCount> getTopTags(final int countLimit) throws MorriganException {
		try {
			final TopTagsRequest.Builder req = TopTagsRequest.newBuilder();
			if (this.ri.getCollectionName() != null) req.setCollectionName(this.ri.getCollectionName());
			final TopTagsReply resp = blockingStub().topTags(req.build());
			return rpcTagAndCountToMn(resp.getTagList());
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("topTags() RPC failed: " + e.toString(), e);
		}
	}

	@Override
	public List<TagAndCount> tagSearch(final String query, final MatchMode mode, final int resLimit) throws MorriganException {
		final TagSearchMode rpcMode;
		switch (mode) {
		case PREFIX:
			rpcMode = TagSearchMode.TAG_STARTS_WITH;
			break;
		case SUBSTRING:
			rpcMode = TagSearchMode.TAG_CONTAINS;
			break;
		default:
			throw new IllegalArgumentException();
		}

		try {
			final SearchTagsReply resp = blockingStub().searchTags(SearchTagsRequest.newBuilder()
					.setQuery(query)
					.setMode(rpcMode)
					.build());
			return rpcTagAndCountToMn(resp.getTagList());
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("topTags() RPC failed: " + e.toString(), e);
		}
	}

	private static List<TagAndCount> rpcTagAndCountToMn(final List<MediaToadProto.TagAndCount> r) {
		return r.stream()
				.map(t -> new TagAndCount(new RpcTag(t.getTag()), t.getCount()))
				.collect(Collectors.toList());
	}

	@Override
	public void setItemEnabled(final MediaItem item, final boolean enabled) throws MorriganException {
		final MediaItem latestItem = this.itemCache.getForId(item.getId());
		if (latestItem == null) throw new IllegalStateException("Not in cache: " + item.getId());

		try {
			blockingStub().updateExcluded(UpdateExcludedRequest.newBuilder()
					.addChange(ExcludedChange.newBuilder()
							.setId(item.getRemoteId())
							.setExcluded(!enabled)
							.build())
					.build());

			this.itemCache.modifyEntry(item, i -> i.withEnabled(enabled));
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("updateExcluded() RPC failed: " + e.toString(), e);
		}
	}

	@Override
	public void incTrackEndCnt(final MediaItem item, final boolean completed, final long startTimeMillis) throws MorriganException {
		try {
			blockingStub().recordPlayback(RecordPlaybackRequest.newBuilder()
					.setId(item.getRemoteId())
					.setCompleted(completed)
					.setStartTimeMillis(startTimeMillis)
					.build());

			this.itemCache.modifyEntry(item, i -> i.withPlayback(completed, startTimeMillis));
		}
		catch (final StatusRuntimeException e) {
			throw new MorriganException("recordPlayback() RPC failed: " + e.toString(), e);
		}
	}

}
