package morrigan.model.media.test;

import java.io.File;
import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.rules.TemporaryFolder;

import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.MediaItem;
import morrigan.model.media.MediaItem.MediaType;
import morrigan.model.media.MediaList;
import morrigan.model.media.MediaNode;
import morrigan.model.media.internal.db.DefaultMediaItemFactory;
import morrigan.model.media.internal.db.LocalMediaDb;
import morrigan.model.media.internal.db.MediaDbConfig;
import morrigan.model.media.internal.db.MediaSqliteLayer;
import morrigan.sqlitewrapper.DbException;
import morrigan.util.MimeType;

public class TestMediaDb extends LocalMediaDb {

	private static final String NAME = "testDb";

	private static final Random RND = new Random(System.currentTimeMillis());
	private static final AtomicInteger newDbCounter = new AtomicInteger(0);
	private static final AtomicInteger newTrackCounter = new AtomicInteger(0);

	private final List<MediaNode> nodes = new ArrayList<>();
	private final Map<String, MediaList> childNodes = new HashMap<>();
	private final TemporaryFolder tmp;

	public static int getTrackNumber() {
		return newTrackCounter.getAndIncrement();
	}

	public TestMediaDb () throws DbException, MorriganException {
		this((TemporaryFolder) null);
	}

	public TestMediaDb (final TemporaryFolder tmp) throws DbException, MorriganException {
		this(NAME + newDbCounter.getAndIncrement(), true, tmp);
	}

	public TestMediaDb (final String name) throws DbException, MorriganException {
		this(name, true);
	}

	public TestMediaDb (final String name, final boolean autoCommit) throws DbException, MorriganException {
		this(name, autoCommit, null);
	}

	public TestMediaDb (final String name, final boolean autoCommit, final TemporaryFolder tmp) throws DbException, MorriganException {
		super(name, new MediaDbConfig(name, null));
		final DefaultMediaItemFactory itemFactory = new DefaultMediaItemFactory(this);
		setDbLayer(new MediaSqliteLayer("file:" + name + "?mode=memory&cache=shared", autoCommit, itemFactory));
		read();
		this.tmp = tmp;
	}

	public void addNode(final MediaNode node) {
		this.nodes.add(node);
	}
	@Override
	public boolean hasNodes() {
		return this.nodes.size() > 0;
	}
	@Override
	public String getNodeId() {
		return "0"; // TODO allow setting this?
	}
	@Override
	public List<MediaNode> getSubNodes() throws MorriganException {
		return this.nodes;
	}
	public void addChildNode(final String id, final MediaList node) {
		this.childNodes.put(id, node);
	}
	@Override
	public MediaList makeNode(final String id, final String title) throws MorriganException {
		return this.childNodes.get(id);
	}

	public MediaItem addTestTrack() throws MorriganException, DbException, IOException {
		return addTestTrack(MimeType.MP3);
	}

	public MediaItem addTestTrack(final MimeType mimeType) throws MorriganException, DbException, IOException {
		final int n = getTrackNumber();
		String filename = String.format("some_media_file_%s." + mimeType.getExt(), n);
		File file = this.tmp != null
				? this.tmp.newFile(filename)
				: new File(filename);
		return addTestTrack(file,
				BigInteger.TEN.add(BigInteger.valueOf(2 * n)),
				BigInteger.TEN.add(BigInteger.valueOf((2 * n) + 1)));
	}

	public MediaItem addTestTrack (final File file) throws MorriganException, DbException {
		return addTestTrack(file, new BigInteger(128, RND), new BigInteger(128, RND));
	}

	public MediaItem addTestTrack (final BigInteger md5, final BigInteger sha1) throws MorriganException, DbException {
		return addTestTrack(new File(String.format("some_media_file_%s.ext", getTrackNumber())), md5, sha1);
	}

	public MediaItem addTestTrack (final File file, final BigInteger md5, final BigInteger sha1) throws MorriganException, DbException {
		final long lastPlayed = System.currentTimeMillis() - TimeUnit.MINUTES.toMillis(RND.nextInt(144000));
		return addTestTrack(file, md5, sha1, lastPlayed, System.currentTimeMillis());
	}

	public MediaItem addTestTrack (final File file, final BigInteger md5, final BigInteger sha1, final long lastPlayed, final long dateAdded) throws MorriganException, DbException {
		addFile(MediaType.TRACK, file);
		final MediaItem track = getByFile(file); // Workaround so dbRowId is filled in.
		setItemMd5(track, md5);
		setItemSha1(track, sha1);
		setTrackDateLastPlayed(track, new Date(lastPlayed));
		setItemDateAdded(track, new Date(dateAdded));
		return track;
	}

	public void printContent(final String prefix) {
		System.out.println(prefix + ": TestDb " + getListName() + " has " + size() + " items:");
		final List<MediaItem> items = getMediaItems();
		for (final MediaItem i :  items) {
			System.out.print(i.isMissing() ? "M" : "-");
			System.out.print(i.isEnabled() ? "-" : "D");
			System.out.print(" ");
			System.out.println(i.getFilepath());
		}
	}

}
