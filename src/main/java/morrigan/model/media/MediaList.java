package morrigan.model.media;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.lang3.StringUtils;

import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.MediaItem.MediaType;
import morrigan.model.media.SortColumn.SortDirection;
import morrigan.player.PlaybackOrder;
import morrigan.player.contentproxy.ContentProxy;
import morrigan.sqlitewrapper.DbException;


public interface MediaList extends List<AbstractItem> {

	void dispose ();

	ListRef getListRef();
	default ListRefWithTitle getListRefWithTitle() {
		return new ListRefWithTitle(getListRef(), getLongListName());
	}

	String getListName();

	/**
	 * Might include additional context, such as the server name.
	 */
	default String getLongListName() {
		return getListName();
	}

	UUID getUuid();

	/**
	 * Attempt to establish any necessary state or connections.
	 * Returns false if unable to do so by can maybe try again later.
	 * TODO should this be a tri-state with a perm-failed option?
	 */
	default boolean makeReady() {
		return true;
	}

	DirtyState getDirtyState ();
	void setDirtyState (DirtyState state);

	/**
	 * A change event will occur every time the state might have changed.
	 */
	void addChangeEventListener (MediaListChangeListener listener);
	void removeChangeEventListener (MediaListChangeListener listener);
	MediaListChangeListener getChangeEventCaller ();

	List<MediaItem> getMediaItems();

	/**
	 * This is the signal to read any source data needed.
	 * This will be called soon after the constructor and before
	 * any content is read.
	 * It may be called when no work needs doing and its
	 * up to the implemented to track this.
	 */
	void read () throws MorriganException;
	void forceRead () throws MorriganException;
	long getDurationOfLastRead();

	default MediaList resolveRef(ListRef ref) throws MorriganException {
		if (ref == null) return null;
		if (ref.getType() != getListRef().getType()) throw new IllegalArgumentException();
		if (canMakeView() && StringUtils.isNotBlank(ref.getSearch())) return makeView(ref.getSearch());
		if (hasNodes() && StringUtils.isNotBlank(ref.getNodeId())) return makeNode(ref.getNodeId(), null);
		return null;
	}

	default boolean hasNodes() {
		return false;
	}
	default String getNodeId() {
		throw new UnsupportedOperationException();
	}
	default MediaList makeNode(String nodeId, String title) throws MorriganException {
		throw new UnsupportedOperationException();
	}
	default List<MediaNode> getSubNodes() throws MorriganException {
		throw new UnsupportedOperationException();
	}

	default String prepairRemoteLocation(MediaItem item, ContentProxy contentProxy) {
		return item.getRemoteLocation();
	}

	default MediaItem findCoverArt(MediaItem item) throws MorriganException {
		return null;
	}

	default boolean canMakeView() {
		return false;
	}
	default MediaList makeView(String filter) throws MorriganException {
		throw new UnsupportedOperationException();
	}

	default boolean canSort() {
		return false;
	}
	default List<SortColumn> getSuportedSortColumns() throws MorriganException {
		throw new UnsupportedOperationException();
	}
	default SortColumn getSortColumn() {
		throw new UnsupportedOperationException();
	}
	default SortDirection getSortDirection() {
		throw new UnsupportedOperationException();
	}
	default void setSort(SortColumn column, SortDirection direction) throws MorriganException {
		throw new UnsupportedOperationException();
	}

	List<PlaybackOrder> getSupportedChooseMethods() throws MorriganException;
	PlaybackOrder getDefaultChooseMethod();
	MediaItem chooseItem(PlaybackOrder order, MediaItem previousItem) throws MorriganException;

	void addItem (MediaItem item);
	void removeItem (MediaItem item) throws MorriganException;

	void setItemDateAdded (MediaItem item, Date date) throws MorriganException;
	void setItemMd5 (MediaItem item, BigInteger md5) throws MorriganException;
	void setItemSha1 (MediaItem item, BigInteger sha1) throws MorriganException;
	void setItemDateLastModified (MediaItem item, Date date) throws MorriganException;
	void setItemEnabled (MediaItem item, boolean value) throws MorriganException;
	void setItemMissing (MediaItem item, boolean value) throws MorriganException;
	void setRemoteLocation (MediaItem track, String remoteLocation) throws MorriganException; // TODO unused?
	void persistTrackData (MediaItem track) throws MorriganException;

	File copyItemFile (MediaItem item, File targetDirectory) throws MorriganException;

	default void serveItemHttp(MediaItem item, HttpServletRequest req, HttpServletResponse resp) throws IOException {
		throw new UnsupportedOperationException("Not implemented.");
	}

	default void copyItemToOutputStream(MediaItem item, OutputStream os) throws IOException {
		throw new UnsupportedOperationException("Not implemented.");
	}

	// TODO CLEANUP move tag methods that are only used by DBs to MediaDb.
	// TODO move tag methods to MediaItem?

	List<TagAndCount> getTopTags (int countLimit) throws MorriganException;
	List<TagAndCount> tagSearch (String query, MatchMode mode, int resLimit) throws MorriganException;
	boolean hasTagsIncludingDeleted (MediaItem item) throws MorriganException;
	boolean hasTag (MediaItem item, String tag, MediaTagType type, MediaTagClassification mtc) throws MorriganException;

	List<MediaTag> getTagsIncludingDeleted (MediaItem item) throws MorriganException;

	/**
	 * A replacement for getTags and getTagsIncludingDeleted that returns a helpful collection object.
	 */
	ItemTags readTags (MediaItem item) throws MorriganException;

	void addTag (MediaItem item, String tag) throws MorriganException;
	void addTag (MediaItem item, String tag, MediaTagType type, String mtc) throws MorriganException;
	void addTag (MediaItem item, String tag, MediaTagType type, String mtc, Date modified, boolean deleted) throws MorriganException;
	void moveTags (MediaItem fromItem, MediaItem toItem) throws MorriganException;
	void removeTag (MediaItem item, MediaTag tag) throws MorriganException;
	void clearTags (MediaItem item) throws MorriganException;

	/**
	 * Returns existing album if it already exists.
	 * Name is case-insensitive.
	 */
	MediaAlbum createAlbum (String name) throws MorriganException;
	/**
	 * Get album, or null if not found.
	 */
	MediaAlbum getAlbumById(String id) throws MorriganException;
	void removeAlbum (MediaAlbum album) throws MorriganException;
	Collection<MediaAlbum> getAlbums () throws MorriganException;
	Collection<MediaItem> getAlbumItems (MediaType mediaType, MediaAlbum album) throws MorriganException;
	/**
	 * Will have no effect if already in album.
	 */
	void addToAlbum (MediaAlbum album, MediaItem item) throws MorriganException;
	void removeFromAlbum (MediaAlbum album, MediaItem item) throws MorriganException;
	/**
	 * Returns number of items removed.
	 */
	int removeFromAllAlbums (MediaItem item) throws MorriganException;

	/**
	 * @return Cover art item or null.
	 */
	MediaItem findAlbumCoverArt(MediaAlbum album) throws MorriganException;

	default List<MediaItem> search (MediaType mediaType, String term, int maxResults) throws MorriganException {
		return search(mediaType, term, maxResults, (SortColumn[]) null, (SortDirection[]) null, false);
	}
	default List<MediaItem> search (MediaType mediaType, String term, int maxResults, SortColumn sortColumn, SortDirection sortDirection, boolean includeDisabled) throws MorriganException {
		return search(mediaType, term, maxResults, new SortColumn[] { sortColumn }, new SortDirection[] { sortDirection }, includeDisabled);
	}
	List<MediaItem> search (MediaType mediaType, String term, int maxResults, SortColumn[] sortColumns, SortDirection[] sortDirections, boolean includeDisabled) throws MorriganException;

	/**
	 * identifer (previously filepath) is anything the list identifies entries by, eg could also be an ID.
	 * has to match getByFile() and MediaItem.getId().
	 */
	FileExistance hasFile (String identifer) throws MorriganException, DbException;

	/**
	 * identifer (previously filepath) is anything the list identifies entries by, eg could also be an ID.
	 * has to match hasFile() and MediaItem.getId().
	 */
	MediaItem getByFile (String identifer) throws MorriganException;

	default boolean canGetByMd5() {
		return false;
	}
	default MediaItem getByMd5 (BigInteger md5) throws DbException {
		throw new UnsupportedOperationException();
	}

//	- - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - -
// track

	/**
	 * Adds n.
	 */
	void incTrackStartCnt (MediaItem item, long n) throws MorriganException;
	/**
	 * Adds 1 and sets last played date.
	 */
	void incTrackStartCnt (MediaItem item) throws MorriganException;
	void setTrackStartCnt (MediaItem item, long n) throws MorriganException;

	/**
	 * Adds n.
	 */
	void incTrackEndCnt (MediaItem item, long n) throws MorriganException;
	/**
	 * Adds 1.
	 */
	void incTrackEndCnt (MediaItem item, boolean completed, long startTimeMillis) throws MorriganException;
	void setTrackEndCnt (MediaItem item, long n) throws MorriganException;

	void setTrackDuration (MediaItem item, int duration) throws MorriganException;
	void setTrackDateLastPlayed (MediaItem item, Date date) throws MorriganException;

	DurationData getTotalDuration ();

//	- - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - -
// picture

	void setPictureWidthAndHeight (MediaItem item, int width, int height) throws MorriganException;

//	- - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - -
// mixed

	void setItemMimeType (MediaItem item, String newType) throws MorriganException;
	void setItemMediaType (MediaItem item, MediaType newType) throws MorriganException;

//	- - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - -
}
