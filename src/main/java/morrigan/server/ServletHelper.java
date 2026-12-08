package morrigan.server;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Enumeration;
import java.util.List;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.io.IOUtils;
import org.eclipse.jetty.http.HttpHeader;
import org.eclipse.jetty.server.InclusiveByteRange;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import morrigan.util.StringHelper;

public final class ServletHelper {

	private static final Logger LOG = LoggerFactory.getLogger(ServletHelper.class);

	private ServletHelper () {}

	@SuppressWarnings("resource")
	public static void error (final HttpServletResponse resp, final int status, final String msg) throws IOException {
		resp.reset();
		resp.setStatus(status);
		resp.setContentType("text/plain");
		resp.getWriter().println("HTTP Error "+status+": " + msg);
	}

	public static String getReqPath(final HttpServletRequest req, final String relativeContextPath) {
		String reqPath = req.getRequestURI();
		reqPath = StringHelper.removeStart(reqPath, MorriganServer.REVERSE_PROXY_PREFIX);
		if (reqPath.startsWith(relativeContextPath)) {
			reqPath = reqPath.substring(relativeContextPath.length());
		}
		else if (reqPath.startsWith("/" + relativeContextPath)) {
			reqPath = reqPath.substring(relativeContextPath.length() + 1);
		}
		return reqPath;
	}

	public static void serveFile(final File file, final String contentType, final HttpServletRequest req, final HttpServletResponse resp) throws IOException {
		if ("HEAD".equals(req.getMethod())) {
			resp.setContentLengthLong(file.length());
			resp.setContentType(contentType);
			resp.setDateHeader(HttpHeader.LAST_MODIFIED.asString(), file.lastModified());
			return;
		}
		if (!"GET".equals(req.getMethod())) {
			resp.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
			return;
		}

		final long ifModTime = req.getDateHeader(HttpHeader.IF_MODIFIED_SINCE.toString());
		if (ifModTime > 0L && ifModTime >= file.lastModified()) {
			resp.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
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

		resp.setContentType(contentType);
		resp.setDateHeader(HttpHeader.LAST_MODIFIED.asString(), file.lastModified());

		if (range != null) {
			resp.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT);
			resp.setContentLengthLong(range.getSize());
			resp.setHeader(HttpHeader.ACCEPT_RANGES.asString(), "bytes");
			resp.setHeader(HttpHeader.CONTENT_RANGE.asString(), range.toHeaderRangeString(file.length()));
			copyFileToResp(file, range.getFirst(), range.getSize(), resp);
		}
		else {
			resp.setContentLengthLong(file.length());
			copyFileToResp(file, 0, file.length(), resp);
		}
	}

	private static void copyFileToResp(final File file, final long skip, final long length, final HttpServletResponse resp) throws IOException {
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

//	- - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - -

	public static boolean readParamBoolean (final HttpServletRequest req, final String name, final boolean defRet) {
		final Boolean b = readParamBoolean(req, name);
		if (b != null) return b;
		return defRet;
	}

	public static Boolean readParamBoolean (final HttpServletRequest req, final String name) {
		final String raw = StringHelper.downcase(StringHelper.trimToNull(req.getParameter(name)));
		if ("true".equals(raw)) {
			return true;
		}
		else if ("false".equals(raw)) {
			return false;
		}
		return null;
	}

	public static int readParamInteger (final HttpServletRequest req, final String name, final int defVal) {
		final Integer ret = readParamInteger(req, name);
		if (ret != null) return ret.intValue();
		return defVal;
	}

	public static Integer readParamInteger (final HttpServletRequest req, final String name) {
		final String raw = StringHelper.trimToNull(req.getParameter(name));
		if (raw == null) return null;
		try {
			return Integer.parseInt(raw);
		}
		catch (final NumberFormatException e) {
			return null;
		}
	}

	public static String readRequiredParam(final HttpServletRequest req, final HttpServletResponse resp, final String param, final int minLength) throws IOException {
		final String[] vals = req.getParameterValues(param);
		if (vals != null && vals.length > 1) {
			error(resp, HttpServletResponse.SC_BAD_REQUEST, "Param has multiple values: " + param);
			return null;
		}
		final String p = vals != null ? vals[0].trim() : null;
		if (p == null || p.length() < minLength) {
			error(resp, HttpServletResponse.SC_BAD_REQUEST, "Param missing: " + param);
			return null;
		}
		return p;
	}


//	- - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - -

	public static Cookie findCookie (final HttpServletRequest req, final String name) {
		final Cookie[] cookies = req.getCookies();
		if (cookies == null) return null;

		for (final Cookie cookie : cookies) {
			if (name.equals(cookie.getName())) return cookie;
		}

		return null;
	}

}
