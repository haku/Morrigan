package morrigan;

import java.io.File;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.kohsuke.args4j.Option;

public class Args {

	private List<ServerPlayerArgs> serverPlayers = new ArrayList<>();
	private List<RemoteArgs> remotes = new ArrayList<>();

	@Option(name = "--configpath", usage = "Path to config directory, defaults to $HOME/.morrigan", metaVar = "PATH") private String configPath;

	@Option(name = "--dlna", usage = "Enable DLNA.") private boolean dlna;
	@Option(name = "--dlna-player-control", usage = "Allow players to be controlled remotely via DLNA.") private boolean dlnaPlayerControl;

	@Option(name = "--http", usage = "Local port to bind HTTP UI to.", metaVar = "PORT") private int httpPort = -1;
	@Option(name = "--interface", usage = "Hostname or IP address of interface to bind to.") private String iface;
	@Option(name = "--origin", usage = "Hostname or IP address for CORS origin.  Can use more than once.") private List<String> origins;
	@Option(name = "--insecure-cookies", usage = "Do not mark auth cookie as secure.") private boolean insecureCookies = false;

	@Option(name = "--ssh", usage = "Local port to bind SSH UI to.", metaVar = "PORT") private int sshPort = -1;
	@Option(name = "--sshinterface",
			usage = "Hostname or IP address of interface to bind to, supersedes --interface for ssh.  Can use more than once.")
	private List<String> sshIfaces;

	@Option(name = "--vlcdiscovery", usage = "Use VLC discovery to find renderers.") private boolean vlcDiscovery;

	@Option(name = "--webroot", usage = "Override static file location, useful for UI dev.") private String webRoot;
	@Option(name = "--verbose", aliases = { "-v" }, usage = "print log lines for various events.") private boolean verboseLog = false;
	@Option(name = "--accesslog", usage = "Print log line after each HTTP request.") private boolean printAccessLog;

	@Option(name = "--player", metaVar = "NAME", usage = "Add named server player instance.")
	private void addServerPlayer(final String name) {
		this.serverPlayers.add(new ServerPlayerArgs(name));
	}

	@Option(name = "--vlcarg", metaVar = "--foo=bar", usage = "Extra VLC arg, use once for each arg, only applies to --player to left of this arg.")
	private void addVlcArg(final String arg) {
		checkServerPlayerExists();
		this.serverPlayers.get(this.serverPlayers.size() - 1).addVlcArg(arg);
	}


	@Option(name = "--remote",
			usage = "HTTP(S) address of remote instance.  Follow with --remote-* args to set name and optional collection.",
			metaVar = "https://example.com/")
	private void addRemote(final String url) {
		this.remotes.add(new RemoteArgs(url));
	}

	@Option(name = "--remote-name", metaVar = "my-rpc-remote-name", usage = "Set UI name for remote.")
	private void setRemoteName(final String name) throws ArgsException {
		checkRemoteExists();
		this.remotes.get(this.remotes.size() - 1).localName = name;
	}

	@Option(name = "--remote-collection", metaVar = "My Collection", usage = "Set collection name to filter remote by (optional).")
	private void setRemoteCollection(final String collectionName) throws ArgsException {
		checkRemoteExists();
		this.remotes.get(this.remotes.size() - 1).collectionName = collectionName;
	}

	@Option(name = "--remote-sort-by-name", metaVar = "0", usage = "Alt name when ordering in UI (optional).")
	private void setRemoteSortByName(final String sortByName) throws ArgsException {
		checkRemoteExists();
		this.remotes.get(this.remotes.size() - 1).sortByName = sortByName;
	}

	private void checkRemoteExists() throws ArgsException {
		if (this.remotes.size() < 1) throw new ArgsException("--remote-* arg must be after a --remote arg.");
	}

	public List<RemoteArgs> getRemotes() {
		if (this.remotes == null) return Collections.emptyList();
		return this.remotes;
	}

	public static class RemoteArgs {
		private final String url;
		private String localName;
		private String collectionName;
		private String sortByName;

		public RemoteArgs(final String url) {
			this.url = url;
		}
		public RemoteArgs(final String url, String localName, String collectionName) {
			this.url = url;
			this.localName = localName;
			this.collectionName = collectionName;
		}

		public String getUrl() {
			return this.url;
		}
		public String getLocalName() {
			return this.localName;
		}
		public String getCollectionName() {
			return this.collectionName;
		}
		public String getSortByName() {
			return this.sortByName;
		}
	}


	public String getConfigPath() {
		return this.configPath;
	}

	public String getInterface () {
		return this.iface;
	}

	/**
	 * Returns null for no interfaces.
	 * Never returns an empty list.
	 */
	public List<InetAddress> getSshInterfaces() throws UnknownHostException {
		if (this.sshIfaces == null || this.sshIfaces.size() < 1) return null;
		final List<InetAddress> ret = new ArrayList<>();
		for (final String i : this.sshIfaces) {
			ret.add(InetAddress.getByName(i));
		}
		return Collections.unmodifiableList(ret);
	}

	public List<String> getOrigins() {
		if (this.origins == null) return Collections.emptyList();
		return this.origins;
	}

	public boolean isInsecureCookies() {
		return this.insecureCookies;
	}

	public int getHttpPort() {
		return this.httpPort;
	}

	public int getSshPort() {
		return this.sshPort;
	}

	public boolean isDlna() {
		return this.dlna;
	}

	public boolean isDlnaPlayerControl() {
		return this.dlnaPlayerControl;
	}

	public List<ServerPlayerArgs> getServerPlayers() {
		checkServerPlayerExists();
		return this.serverPlayers;
	}

	private void checkServerPlayerExists() {
		if (this.serverPlayers.size() < 1) {
			this.serverPlayers.add(new ServerPlayerArgs("Server"));
		}
	}

	public boolean isVerboseLog() {
		return this.verboseLog;
	}

	public boolean isPrintAccessLog() {
		return this.printAccessLog;
	}

	public boolean isVlcDiscovery() {
		return this.vlcDiscovery;
	}

	public File getWebRoot() throws ArgsException {
		return checkIsDirOrNull(this.webRoot);
	}

	private static File checkIsDirOrNull(final String path) throws ArgsException {
		if (path == null) return null;
		final File f = new File(path);
		if (!f.exists()) throw new ArgsException("Not found: " + f.getAbsolutePath());
		if (!f.isDirectory()) throw new ArgsException("Not directory: " + f.getAbsolutePath());
		return f;
	}

	public static class ServerPlayerArgs {
		private final String name;
		private final List<String> vlcArgs = new ArrayList<>();

		public ServerPlayerArgs(final String name) {
			this.name = name;
		}

		public void addVlcArg(final String arg) {
			this.vlcArgs.add(arg);
		}

		public String getName() {
			return this.name;
		}

		public List<String> getVlcArgs() {
			return this.vlcArgs;
		}
	}

	public static class ArgsException extends Exception {
		private static final long serialVersionUID = 4160594293982918286L;
		public ArgsException(final String msg) {
			super(msg);
		}
	}

}
