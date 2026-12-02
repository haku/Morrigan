package morrigan.transcode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

import com.google.common.annotations.VisibleForTesting;

import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.ItemTags;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaList;
import morrigan.player.contentproxy.ContentProxy;
import morrigan.util.ChecksumHelper;

public class TranscodeInput {

	public static TranscodeInput mkInput(final TranscodeContext context, final MediaList list, final MediaItem item) throws MorriganException, IOException {
		return mkInput(context, list, item, list != null ? list.readTags(item) : ItemTags.EMPTY);
	}

	public static TranscodeInput mkInput(final TranscodeContext context, final MediaList list, final MediaItem item, final ItemTags tags) throws IOException {
		if (item == null) throw new IllegalArgumentException("item required.");
		if (tags == null) throw new IllegalArgumentException("tags required.");

		final String mediaLocation = findMediaLocation(list, item, context.contentProxy);
		return new TranscodeInput(item, tags, mediaLocation);
	}

	private static String findMediaLocation(final MediaList list, final MediaItem item, final ContentProxy contentProxy) throws IOException {
		final String mediaLocation;
		if (item.hasRemoteLocation()) {
			if (list != null) {
				mediaLocation = list.prepairRemoteLocation(item, contentProxy);
			}
			else {
				mediaLocation = item.getRemoteLocation();
			}
		}
		else {
			mediaLocation = item.getFilepath();
			if (!Files.isReadable(Paths.get(mediaLocation))) throw new IOException("File not found for item " + item + ": " + mediaLocation);
		}
		return mediaLocation;
	}

	private final MediaItem item;
	private final ItemTags tags;
	private final String mediaLocation;

	@VisibleForTesting
	TranscodeInput(final MediaItem item, final ItemTags tags, final String mediaLocation) {
		this.item = item;
		this.tags = tags;
		this.mediaLocation = mediaLocation;
	}

	@Override
	public String toString() {
		return String.format("TranscodeInput{%s}", this.mediaLocation);
	}

	public String getTitle() {
		return this.item.getTitle();
	}

	public int getDuration() {
		return this.item.getDuration();
	}

	public String getMimeType() {
		return this.item.getMimeType();
	}

	public long getLastModifiedMillis() {
		return this.item.getDateLastModified().getTime();
	}

	public ItemTags getTags() {
		return this.tags;
	}

	public String getMediaLocation() {
		return this.mediaLocation;
	}

	/**
	 * file name to use for cache file, does not include a file extension.
	 */
	public String cacheKey(final Transcode transcode) {
		final String base;
		if (this.item.hasRemoteLocation()) {
			if (this.item.getSha1() == null) throw new IllegalArgumentException("Transcode input item must have a SHA1.");
			base = ChecksumHelper.sha1String(this.item.getSha1());
		}
		else {
			// TODO migrate to using SHA1 for local inputs also.
			base = ChecksumHelper.md5(this.item.getFilepath()).toString(16);
		}
		return base + "_" + transcode.getSymbolicName();
	}

}
