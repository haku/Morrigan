package morrigan.player.contentproxy;

import java.io.IOException;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public interface ContentServer {

	void doHeadOrGet(boolean isHead, HttpServletRequest req, HttpServletResponse resp, String listId, String itemId) throws IOException;

}
