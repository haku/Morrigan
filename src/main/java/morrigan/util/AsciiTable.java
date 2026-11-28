package morrigan.util;

import java.io.PrintWriter;
import java.util.Map;
import java.util.Map.Entry;

import com.google.common.collect.Maps;
import com.google.common.collect.Table;

public final class AsciiTable {

	private static final String COLUMN_SEPARATOR = " | ";

	private AsciiTable () {
		throw new AssertionError();
	}

	public static <R, C, V> void printTable (final Table<R, C, V> table, final PrintWriter w) {
		final int rowKeyWidth = findRowKeyWidest(table);
		final Map<C, Integer> colWidths = measureColumnWidths(table);
		printHeader(table, rowKeyWidth, colWidths, w);
		printRows(table, rowKeyWidth, colWidths, w);
	}

	private static <R, C, V> int findRowKeyWidest (final Table<R, C, V> table) {
		int rowKeyWidth = 1;
		for (final R rowKey : table.rowKeySet()) {
			rowKeyWidth = Math.max(rowKeyWidth, rowKey.toString().length());
		}
		return rowKeyWidth;
	}

	private static <R, C, V> Map<C, Integer> measureColumnWidths (final Table<R, C, V> table) {
		final Map<C, Integer> colWidths = Maps.newHashMap();
		if (table.size() > 0) {
			for (final Entry<C, Map<R, V>> column : table.columnMap().entrySet()) {
				int width = column.getKey().toString().length();
				for (final V cell : column.getValue().values()) {
					width = Math.max(width, cell.toString().length());
				}
				colWidths.put(column.getKey(), Integer.valueOf(width));
			}
		}
		else {
			for (final C col : table.columnKeySet()) {
				colWidths.put(col, Integer.valueOf(col.toString().length()));
			}
		}
		return colWidths;
	}

	private static <R, C, V> void printHeader (final Table<R, C, V> table, final int rowKeyWidth, final Map<C, Integer> colWidths, final PrintWriter w) {
		w.print(padRight("", rowKeyWidth));
		for (final C col : table.columnKeySet()) {
			w.print(COLUMN_SEPARATOR);
			w.print(padRight(col, colWidths.get(col).intValue()));
		}
		w.println();
	}

	private static <R, C, V> void printRows (final Table<R, C, V> table, final int rowKeyWidth, final Map<C, Integer> colWidths, final PrintWriter w) {
		for (final Entry<R, Map<C, V>> entry : table.rowMap().entrySet()) {

			w.print(padRight(entry.getKey(), rowKeyWidth));
			for (final C col : table.columnKeySet()) {
				w.print(COLUMN_SEPARATOR);
				w.print(padRight(entry.getValue().get(col), colWidths.get(col).intValue()));
			}
			w.println();
		}
	}

	private static String padRight (final Object s, final int n) {
		return String.format("%1$-" + n + "s", s != null ? s : "");
	}

}
