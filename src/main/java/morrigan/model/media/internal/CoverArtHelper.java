package morrigan.model.media.internal;

import java.io.File;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import morrigan.model.media.MediaItem;

public class CoverArtHelper {

	private static final List<String> DIR_FILE_NAMES = List.of("folder", "cover", "album");

	private CoverArtHelper() {
		throw new AssertionError();
	}

	public static MediaItem findCoverArt(final MediaItem item, final Collection<MediaItem> possiblePics) {
		if (possiblePics == null || possiblePics.size() < 1) return null;

		final Map<MediaItem, String> names = toItemAndName(possiblePics);
		final String lcaseBaseName = removeExt(fileNameFromPath(item.getFilepath())).toLowerCase(Locale.UK);

		// Same name but with different case and extension.
		for (final Entry<MediaItem, String> e : names.entrySet()) {
			if (removeExt(e.getValue()).equals(lcaseBaseName)) return e.getKey();
		}

		// Image starts with the same name but with different case.
		for (final Entry<MediaItem, String> e : names.entrySet()) {
			if (e.getValue().startsWith(lcaseBaseName)) return e.getKey();
		}

		return findConventionalNamed(names);
	}

	public static MediaItem findCoverArt(final Collection<MediaItem> possiblePics) {
		if (possiblePics == null || possiblePics.size() < 1) return null;

		final Map<MediaItem, String> names = toItemAndName(possiblePics);
		final MediaItem c = findConventionalNamed(names);
		if (c != null) return c;

		return possiblePics.iterator().next();
	}

	private static MediaItem findConventionalNamed(final Map<MediaItem, String> names) {
		for (final String name : DIR_FILE_NAMES) {
			final Optional<MediaItem> match = names.entrySet().stream()
					.filter(e -> e.getValue().startsWith(name))
					.map(e -> e.getKey())
					.findFirst();
			if (match.isPresent()) return match.get();
		}
		return null;
	}

	private static Map<MediaItem, String> toItemAndName(final Collection<MediaItem> possiblePics) {
		return possiblePics.stream()
				.collect(Collectors.toMap(
						Function.identity(),
						v -> fileNameFromPath(v.getFilepath()).toLowerCase(Locale.UK),
						(v1, v2) -> v1,
						() -> new TreeMap<>(MediaItem.Order.FILE_PATH_ASC)));
	}

	// TODO don't go via File to extract file names.

	private static String fileNameFromPath(final String path) {
		return new File(path).getName();
	}

	private static String removeExt(final String name) {
		final int extStart = name.lastIndexOf('.');
		if (extStart < 1) return name;
		return name.substring(0, extStart);
	}

}
