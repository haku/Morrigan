package morrigan.rpc.client;

import java.io.IOException;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.eclipse.jetty.http.HttpHeader;
import org.eclipse.jetty.server.InclusiveByteRange;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import faecommon.mediatoadclient.RpcClient;
import io.grpc.Context;
import io.grpc.Context.CancellableContext;
import io.grpc.StatusRuntimeException;
import mediatoad.rpc.MediaGrpc.MediaBlockingStub;
import mediatoad.rpc.MediaToadProto;
import mediatoad.rpc.MediaToadProto.FileExistance;
import mediatoad.rpc.MediaToadProto.HasMediaReply;
import mediatoad.rpc.MediaToadProto.HasMediaRequest;
import mediatoad.rpc.MediaToadProto.MediaItem;
import mediatoad.rpc.MediaToadProto.ReadMediaReply;
import mediatoad.rpc.MediaToadProto.ReadMediaRequest;
import morrigan.player.contentproxy.ContentServer;

public class RpcContentServlet implements ContentServer {

	private static final Logger LOG = LoggerFactory.getLogger(RpcContentServlet.class);

	private final RpcClient rpcClient;

	public RpcContentServlet(final RpcClient rpcClient) {
		this.rpcClient = rpcClient;
	}

	@Override
	public void doHead(final HttpServletRequest req, final HttpServletResponse resp, final String listId, final String itemId) throws IOException {
		final MediaBlockingStub stub = this.rpcClient.getMediaBlockingStub(listId);

		// TODO cache hasMedia() calls for a few seconds to make it more efficient when vlc decides to make loads of requests seek through the file.
		final HasMediaReply hasMedia = stub.hasMedia(HasMediaRequest.newBuilder().setId(itemId).build());
		if (hasMedia.getExistence() != FileExistance.EXISTS) {
			resp.sendError(HttpServletResponse.SC_NOT_FOUND, "Media not found in remote system: " + itemId);
			return;
		}

		if (can304(hasMedia, req, resp)) return;

		final MediaItem item = hasMedia.getItem();
		resp.setContentLengthLong(item.getFileLength());
		resp.setContentType(item.getMimeType());
		resp.setDateHeader(HttpHeader.LAST_MODIFIED.asString(), item.getFileModifiedMillis());
	}

	@Override
	public void doGet(final HttpServletRequest req, final HttpServletResponse resp, final String listId, final String itemId) throws IOException {
		final MediaBlockingStub stub = this.rpcClient.getMediaBlockingStub(listId);
		serveItemHttp(stub, itemId, req, resp);
	}

	private static boolean can304(final HasMediaReply hasMedia, final HttpServletRequest req, final HttpServletResponse resp) {
		final long ifModTime = req.getDateHeader(HttpHeader.IF_MODIFIED_SINCE.toString());
		if (ifModTime <= 0L || ifModTime < hasMedia.getItem().getFileModifiedMillis()) return false;

		resp.reset();
		resp.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
		return true;
	}

	protected static void serveItemHttp(
			final MediaBlockingStub stub,
			final String itemId,
			final HttpServletRequest req,
			final HttpServletResponse resp) throws IOException {

		// TODO cache hasMedia() calls for a few seconds to make it more efficient when vlc decides to make loads of requests seek through the file.
		final HasMediaReply hasMedia = stub.hasMedia(HasMediaRequest.newBuilder().setId(itemId).build());
		if (hasMedia.getExistence() != FileExistance.EXISTS) {
			resp.sendError(HttpServletResponse.SC_NOT_FOUND, "Media not found in remote system: " + itemId);
			return;
		}

		if (can304(hasMedia, req, resp)) return;

		final Enumeration<String> rangesHeaders = req.getHeaders(HttpHeader.RANGE.asString());
		final InclusiveByteRange range;
		if (rangesHeaders != null && rangesHeaders.hasMoreElements()) {
			final List<InclusiveByteRange> httpRanges = InclusiveByteRange.satisfiableRanges(rangesHeaders, hasMedia.getItem().getFileLength());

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

		// TODO convert StatusRuntimeException to 404, etc.
		// TODO better timeout / deadline handling.

		final ReadMediaRequest.Builder rpcReq = ReadMediaRequest.newBuilder().setId(itemId);
		if (range != null) {
			rpcReq.addRange(MediaToadProto.Range.newBuilder()
					.setFirst(range.getFirst())
					.setLast(range.getLast()).build());
		}

		try (final CancellableContext context = Context.current().withCancellation()) {
			final Context previousContext = context.attach();
			try {
				final Iterator<ReadMediaReply> replies = stub
						.withDeadlineAfter(15, TimeUnit.MINUTES)
						.withOnReadyThreshold(1 * 1024 * 1024)  // default is 32kib.
						.readMedia(rpcReq.build());
				final ReadMediaReply first = replies.next();

				resp.setContentType(first.getMimeType());
				resp.setDateHeader(HttpHeader.LAST_MODIFIED.asString(), hasMedia.getItem().getFileModifiedMillis());

				if (range != null) {
					if (!first.hasRangeIndex()) {
						resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "range_index missing from ReadMediaReply.");
						LOG.warn("range_index missing from ReadMediaReply for: {}", itemId);
						return;
					}

					resp.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT);
					resp.setContentLengthLong(range.getSize());
					resp.setHeader(HttpHeader.ACCEPT_RANGES.asString(), "bytes");
					resp.setHeader(HttpHeader.CONTENT_RANGE.asString(), range.toHeaderRangeString(first.getTotalFileLength()));
				}
				else {
					resp.setContentLengthLong(first.getTotalFileLength());
				}

				@SuppressWarnings("resource")
				final ServletOutputStream outputStream = resp.getOutputStream();
				first.getContent().writeTo(outputStream);
				while (replies.hasNext()) {
					replies.next().getContent().writeTo(outputStream);
				}
			}
			catch (final StatusRuntimeException e) {
				if (!resp.isCommitted()) {
					resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "RPC error: " + e.getStatus());
				}
				context.cancel(e);
			}
			finally {
				context.detach(previousContext);
			}
		}
	}

}
