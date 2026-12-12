package morrigan.rpc.client;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import mediatoad.rpc.MediaToadProto.MediaItem;
import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.EphemeralItem;
import morrigan.model.media.ItemTags;
import morrigan.model.media.MediaTag;
import morrigan.model.media.internal.ItemTagsImpl;

public class RpcMediaItem extends EphemeralItem {

	private final MediaItem rpcItem;
	private final List<MediaTag> tags;

	public RpcMediaItem(final MediaItem rpcItem) {
		this(rpcItem, RpcTag.convertTags(rpcItem.getTagList()));
	}

	public RpcMediaItem(final MediaItem rpcItem, final List<MediaTag> tags) {
		this.rpcItem = rpcItem;
		this.tags = tags;
	}

	@Override
	public boolean sameItemAs(morrigan.model.media.MediaItem other) {
		if (other == null) return false;
		if (this == other) return true;
		if (!(other instanceof RpcMediaItem)) return false;
		final RpcMediaItem that = (RpcMediaItem) other;
		return Objects.equals(this.rpcItem.getId(), that.rpcItem.getId());
	}

	public MediaItem getRpcItem() {
		return this.rpcItem;
	}

	@Override
	public String getRemoteId() {
		return this.rpcItem.getId();
	}

	@Override
	public long getFileSize() {
		return this.rpcItem.getFileLength();
	}

	@Override
	public Date getDateLastModified() {
		return new Date(this.rpcItem.getFileModifiedMillis());
	}

	@Override
	public String getMimeType() {
		return this.rpcItem.getMimeType();
	}

	@Override
	public boolean hasRemoteLocation() {
		return true;
	}

	@Override
	public String getRemoteLocation() {
		throw new UnsupportedOperationException();
	}

	@Override
	public String getCoverArtRemoteLocation() {
		throw new UnsupportedOperationException();
	}

	@Override
	public String getTitle() {
		return this.rpcItem.getTitle();
	}

	@Override
	public int getDuration() {
		return (int) TimeUnit.MILLISECONDS.toSeconds(this.rpcItem.getDurationMillis());
	}

	@Override
	public Date getDateAdded() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public MediaType getMediaType() {
		if (isPlayable()) return MediaType.TRACK;
		if (isPicture()) return MediaType.PICTURE;
		return MediaType.UNKNOWN;
	}

	@Override
	public boolean isEnabled() {
		return !this.rpcItem.getExcluded();
	}

	@Override
	public Date getDateLastPlayed() {
		if (!this.rpcItem.hasLastPlayedMillis()) return null;
		return new Date(this.rpcItem.getLastPlayedMillis());
	}

	@Override
	public long getStartCount() {
		return this.rpcItem.getStartCount();
	}

	@Override
	public long getEndCount() {
		return this.rpcItem.getCompleteCount();
	}

	@Override
	public boolean isPlayable() {
		final String mt = getMimeType();
		if (mt == null) return false;
		return mt.startsWith("video/") || mt.startsWith("audio/");
	}

	@Override
	public boolean isPicture() {
		final String mt = getMimeType();
		if (mt == null) return false;
		return mt.startsWith("image/");
	}

	@Override
	public int getWidth() {
		// TODO Auto-generated method stub
		return 0;
	}

	@Override
	public int getHeight() {
		// TODO Auto-generated method stub
		return 0;
	}

	@Override
	public ItemTags readTags() throws MorriganException {
		// MediaToad RPC does not expose deleted tags.
		return ItemTagsImpl.wrap(this.tags);
	}

	@Override
	public List<MediaTag> getTags() throws MorriganException {
		return this.tags;
	}

	@Override
	public String toString() {
		return String.format("RpcMediaItem{%s, %s}", getRemoteId(), getTitle());
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.rpcItem.getId());
	}

	@Override
	public boolean equals(final Object obj) {
		if (obj == null) return false;
		if (this == obj) return true;
		if (!(obj instanceof RpcMediaItem)) return false;
		final RpcMediaItem that = (RpcMediaItem) obj;
		return Objects.equals(this.rpcItem, that.rpcItem)
				&& Objects.equals(this.tags, that.tags);
	}

	public RpcMediaItem withTag(final MediaTag newTag) {
		final ArrayList<MediaTag> newTags = new ArrayList<>(this.tags);
		newTags.add(newTag);
		return new RpcMediaItem(this.rpcItem, newTags);
	}

	public RpcMediaItem withoutTag(final MediaTag rmTag) {
		final ArrayList<MediaTag> newTags = new ArrayList<>(this.tags);
		newTags.remove(rmTag);
		if (newTags.size() == this.tags.size()) throw new IllegalArgumentException("Failed to remove tag: " + rmTag + " from: " + newTags);
		return new RpcMediaItem(this.rpcItem, newTags);
	}

	public RpcMediaItem withEnabled(final boolean enabled) {
		final MediaItem newItem = MediaItem.newBuilder(this.rpcItem)
				.setExcluded(!enabled)
				.build();
		return new RpcMediaItem(newItem, this.tags);
	}

	public RpcMediaItem withPlayback(final boolean completed, final long startTimeMillis) {
		final MediaItem.Builder builder = MediaItem.newBuilder(this.rpcItem)
				.setStartCount(this.rpcItem.getStartCount() + 1)
				.setLastPlayedMillis(startTimeMillis);
		if (completed) builder.setCompleteCount(this.rpcItem.getCompleteCount() + 1);
		return new RpcMediaItem(builder.build(), this.tags);
	}

}
