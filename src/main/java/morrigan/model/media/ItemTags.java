package morrigan.model.media;

import java.util.Collections;
import java.util.List;

// TODO is there any point this being an interface?
public interface ItemTags {

	/**
	 * All tags excluding deleted tags.
	 * Will not return null.
	 */
	public List<MediaTag> tags();

	/**
	 * All tags with this cls/class/classification.
	 * Does not include deleted tags.
	 * May return null.
	 */
	public default MediaTag newestTagWithCls(final String cls) {
		if (cls == null) throw new IllegalArgumentException("cls can not be null.");
		return tags().stream()
				.filter(t -> t.getClassification() != null && cls.equalsIgnoreCase(t.getClassification().getClassification()))
				.reduce(null, (a, b) -> b.isNewerThan(a) ? b : a);
	}

	/**
	 * Will not return null.
	 */
	public List<MediaTag> tagsIncludingDeleted();

	/**
	 * Will return empty list, not null.
	 * May include deleted tags.
	 */
	public List<MediaTag> startingWith(final String startsWith);

	/**
	 * Note: Will return a tag for a deleted tag.
	 * So that a last modified date can be determined for cache invalidation etc.
	 * Will only return null if there are no matched, included no deleted matched.
	 */
	public default MediaTag newestStartingWith(final String startsWith) {
		final List<MediaTag> matchingTags = startingWith(startsWith);
		if (matchingTags.size() < 1) return null;

		// Look for newest undeleted tag.
		MediaTag newest = null;
		for (final MediaTag tag : matchingTags) {
			if (!tag.isDeleted() && tag.isNewerThan(newest)) newest = tag;
		}

		// If nothing undeleted, how about newest deleted?
		if (newest == null) {
			for (final MediaTag tag : matchingTags) {
				if (tag.isNewerThan(newest)) newest = tag;
			}
		}

		return newest;
	}

	public final ItemTags EMPTY = new ItemTags() {
		@Override
		public List<MediaTag> tags() {
			return Collections.emptyList();
		}

		@Override
		public List<MediaTag> tagsIncludingDeleted() {
			return Collections.emptyList();
		}

		@Override
		public List<MediaTag> startingWith(final String startsWith) {
			return Collections.emptyList();
		}
	};

}
