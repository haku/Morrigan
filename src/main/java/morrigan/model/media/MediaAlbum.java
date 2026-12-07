package morrigan.model.media;

import morrigan.model.db.IDbItem;

// TODO this should be a class.
public interface MediaAlbum extends IDbItem {

	String getId();
	String getName();
	int getTrackCount();
	MediaItem getArt();

}
