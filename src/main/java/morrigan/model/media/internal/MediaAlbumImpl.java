package morrigan.model.media.internal;

import morrigan.model.media.MediaAlbum;
import morrigan.model.media.MediaItem;

public class MediaAlbumImpl implements MediaAlbum {

	private final long dbRowId;
	private final String id;
	private final String name;
	private final int trackCount;
	private final MediaItem art;

	public MediaAlbumImpl(final long dbRowId, final String name, final int trackCount) {
		this.dbRowId = dbRowId;
		this.id = name;
		this.name = name;
		this.trackCount = trackCount;
		this.art = null;
	}

	public MediaAlbumImpl(final String id, final String name, final int trackCount, final MediaItem art) {
		this.dbRowId = -1;
		this.id = id;
		this.name = name;
		this.trackCount = trackCount;
		this.art = art;
	}

	@Override
	public long getDbRowId () {
		return this.dbRowId;
	}

	@Override
	public String getId() {
		return this.id;
	}

	@Override
	public boolean setDbRowId (final long dbRowId) {
		throw new UnsupportedOperationException();
	}

	@Override
	public String getName () {
		return this.name;
	}

	@Override
	public int getTrackCount () {
		return this.trackCount;
	}

	@Override
	public MediaItem getArt() {
		return this.art;
	}

	@Override
	public String toString() {
		return String.format("MediaAlbum{%s, %s, %s}", this.dbRowId >= 0 ? this.dbRowId : this.id, this.name, this.trackCount);
	}

}
