package morrigan.model.media.internal;

import java.io.File;
import java.io.IOException;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaList;
import morrigan.player.contentproxy.ContentServer;
import morrigan.server.ServletHelper;

public class LocalMediaContentServer implements ContentServer {

	private final MediaList list;

	public LocalMediaContentServer(final MediaList list) {
		this.list = list;
	}

	@Override
	public void doHeadOrGet(
			final HttpServletRequest req,
			final HttpServletResponse resp,
			final String listId,
			final String itemId) throws IOException {
		try {
			final MediaItem item = this.list.getByFile(itemId);
			serveItemHttp(req, resp, this.list, item);
		}
		catch (final MorriganException e) {
			throw new IOException(e);
		}
	}

	public static void serveItemHttp(
			final HttpServletRequest req,
			final HttpServletResponse resp,
			final MediaList list,
			final MediaItem item) throws IOException {

		final File file = new File(item.getFilepath());
		ServletHelper.serveFile(file, item.getMimeType(), req, resp);
	}

}
