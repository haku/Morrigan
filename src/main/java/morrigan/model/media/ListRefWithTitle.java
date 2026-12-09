package morrigan.model.media;

import java.util.Comparator;
import java.util.Objects;

public class ListRefWithTitle implements Comparable<ListRefWithTitle> {

	private final ListRef listRef;
	private final String title;
	private final String sortByTitle;

	public ListRefWithTitle(final ListRef listRef, final String title) {
		this(listRef, title, null);
	}

	public ListRefWithTitle(final ListRef listRef, final String title, final String sortByTitle) {
		this.listRef = listRef;
		this.title = title;
		this.sortByTitle = sortByTitle != null ? sortByTitle : title;
	}

	public ListRef getListRef() {
		return this.listRef;
	}

	public String getTitle() {
		return this.title;
	}

	@Override
	public int compareTo(final ListRefWithTitle o) {
		return ListRef.Order.ASC.compare(this.listRef, o.listRef);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.listRef);
	}

	@Override
	public boolean equals(final Object obj) {
		if (obj == null) return false;
		if (this == obj) return true;
		if (!(obj instanceof ListRefWithTitle)) return false;
		final ListRefWithTitle that = (ListRefWithTitle) obj;
		return Objects.equals(this.listRef, that.listRef);
	}

	public enum Order implements Comparator<ListRefWithTitle> {
		TITLE_ASC {
			@Override
			public int compare(final ListRefWithTitle a, final ListRefWithTitle b) {
				final String ap = a.sortByTitle;
				final String bp = b.sortByTitle;
				return (ap != null ? (bp != null ? ap.compareToIgnoreCase(bp) : 1) : -1);
			}
		};
	}

}
