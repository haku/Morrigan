package morrigan.transcode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.ItemTags;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaList;
import morrigan.player.contentproxy.ContentProxy;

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

	public TranscodeInput(final MediaItem item, final ItemTags tags, final String mediaLocation) {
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

}
