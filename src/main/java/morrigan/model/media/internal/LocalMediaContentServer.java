package morrigan.model.media.internal;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Enumeration;
import java.util.List;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.io.IOUtils;
import org.eclipse.jetty.http.HttpHeader;
import org.eclipse.jetty.server.InclusiveByteRange;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaList;
import morrigan.player.contentproxy.ContentServer;

public class LocalMediaContentServer implements ContentServer {

	private static final Logger LOG = LoggerFactory.getLogger(LocalMediaContentServer.class);

	private final MediaList list;

	public LocalMediaContentServer(final MediaList list) {
		this.list = list;
	}

	@Override
	public void doHeadOrGet(
			final boolean isHead,
			final HttpServletRequest req,
			final HttpServletResponse resp,
			final String listId,
			final String itemId) throws IOException {
		try {
			final MediaItem item = this.list.getByFile(itemId);
			serveItemHttp(isHead, req, resp, this.list, item);
		}
		catch (final MorriganException e) {
			throw new IOException(e);
		}
	}

	public static void serveItemHttp(
			final boolean isHead,
			final HttpServletRequest req,
			final HttpServletResponse resp,
			final MediaList list,
			final MediaItem item) throws IOException {

		final File file = new File(item.getFilepath());
		if (can304(file, req, resp)) return;

		if (isHead) {
			resp.setContentLengthLong(file.length());
			resp.setContentType(item.getMimeType());
			resp.setDateHeader(HttpHeader.LAST_MODIFIED.asString(), file.lastModified());
			return;
		}

		final Enumeration<String> rangesHeaders = req.getHeaders(HttpHeader.RANGE.asString());
		final InclusiveByteRange range;
		if (rangesHeaders != null && rangesHeaders.hasMoreElements()) {
			final List<InclusiveByteRange> httpRanges = InclusiveByteRange.satisfiableRanges(rangesHeaders, file.length());

			if (httpRanges == null || httpRanges.size() == 0) {
				resp.sendError(HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE);
				return;
			}

			if (httpRanges.size() > 1) {
				// TODO implement https://www.rfc-editor.org/rfc/rfc2616#section-19.2
				resp.sendError(HttpServletResponse.SC_NOT_ACCEPTABLE, "Multiple range headers not supported.");
				LOG.error("Multiple values in Range header not implemented: {}", httpRanges);
				return;
			}
			range = httpRanges.get(0);
		}
		else {
			range = null;
		}

		resp.setContentType(item.getMimeType());
		resp.setDateHeader(HttpHeader.LAST_MODIFIED.asString(), file.lastModified());

		if (range != null) {
			resp.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT);
			resp.setContentLengthLong(range.getSize());
			resp.setHeader(HttpHeader.ACCEPT_RANGES.asString(), "bytes");
			resp.setHeader(HttpHeader.CONTENT_RANGE.asString(), range.toHeaderRangeString(file.length()));
			serveFile(file, range.getFirst(), range.getSize(), resp);
		}
		else {
			resp.setContentLengthLong(file.length());
			serveFile(file, 0, file.length(), resp);
		}
	}

	private static boolean can304(final File file, final HttpServletRequest req, final HttpServletResponse resp) {
		final long ifModTime = req.getDateHeader(HttpHeader.IF_MODIFIED_SINCE.toString());
		if (ifModTime <= 0L || ifModTime < file.lastModified()) return false;

		resp.reset();
		resp.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
		return true;
	}

	private static void serveFile(final File file, final long skip, final long length, final HttpServletResponse resp) throws IOException {
		try (final InputStream is = new FileInputStream(file)) {
			try (final OutputStream os = resp.getOutputStream()) {
				IOUtils.copyLarge(is, os, skip, length);  // TODO review buffer size.  should it be 64k?
				os.flush();
				resp.flushBuffer();
			}
			catch (final org.eclipse.jetty.io.EofException e) {
				// This happens when the client goes away, its not worth reporting.
			}
		}
	}

}
