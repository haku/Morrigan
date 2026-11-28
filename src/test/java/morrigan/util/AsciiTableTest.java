package morrigan.util;

import static org.junit.Assert.assertEquals;

import java.io.PrintWriter;
import java.io.StringWriter;

import org.junit.Test;

import com.google.common.collect.ImmutableTable;
import com.google.common.collect.ImmutableTable.Builder;

public class AsciiTableTest {

	@Test
	public void itPrintsSinglecolumn () throws Exception {
		final Builder<Integer, String, Object> table = ImmutableTable.builder();
		table.put(Integer.valueOf(0), "col0", "val0");
		StringWriter sw = new StringWriter();
		PrintWriter pw = new PrintWriter(sw);
		AsciiTable.printTable(table.build(), pw);
		assertEquals("  | col0\n0 | val0\n", sw.toString());
	}

	@Test
	public void itDoesNotFailWithNoData () throws Exception {
		final Builder<Integer, String, Object> table = ImmutableTable.builder();
		StringWriter sw = new StringWriter();
		PrintWriter pw = new PrintWriter(sw);
		AsciiTable.printTable(table.build(), pw);
		assertEquals(" \n", sw.toString());
	}

}
