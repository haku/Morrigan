package morrigan.model.media.internal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.ItemTags;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaList;
import morrigan.model.media.MediaTag;
import morrigan.model.media.MediaTagType;
import morrigan.util.StringHelper;

public class ItemTagsImpl implements ItemTags {

	private final List<MediaTag> tagsIncludingDeleted;
	private List<MediaTag> tags;

	private ItemTagsImpl (final List<MediaTag> tags) {
		this.tagsIncludingDeleted = Collections.unmodifiableList(tags);
	}

	public static ItemTags wrap(final List<MediaTag> tags) {
		if (tags == null || tags.size() < 1) return EMPTY;
		return new ItemTagsImpl(tags);
	}

	/**
	 * Will not return null.
	 */
	public static ItemTags forItem (final MediaList list, final MediaItem item) throws MorriganException {
		if (list == null || item == null) return EMPTY;
		return new ItemTagsImpl(list.getTagsIncludingDeleted(item));
	}

	@Override
	public List<MediaTag> tags() {
		if (this.tags == null) {
			this.tags = this.tagsIncludingDeleted.stream().filter(t -> !t.isDeleted()).collect(Collectors.toUnmodifiableList());
		}
		return this.tags;
	}

	@Override
	public List<MediaTag> tagsIncludingDeleted () {
		return this.tagsIncludingDeleted;
	}

	/**
	 * Will return empty list, not null.
	 * May include deleted tags.
	 */
	@Override
	public List<MediaTag> startingWith (final String startsWith) {
		final List<MediaTag> ret = new ArrayList<>();
		for (final MediaTag tag : this.tagsIncludingDeleted) {
			if (tag.getType() == MediaTagType.MANUAL
					&& StringHelper.startsWithIgnoreCase(tag.getTag(), startsWith)) {
				ret.add(tag);
			}
		}
		return ret;
	}

}
