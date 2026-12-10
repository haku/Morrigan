package morrigan.rpc.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

import com.google.common.annotations.VisibleForTesting;

import faecommon.mediatoadclient.RemoteInstance;
import faecommon.mediatoadclient.RpcRemotesManager;
import faecommon.rpc.RpcTarget;
import faecommon.rpc.RpcTarget.RpcConfigException;
import morrigan.Args;
import morrigan.Args.ArgsException;
import morrigan.Args.RemoteArgs;
import morrigan.config.Config;
import morrigan.model.media.ListRef;
import morrigan.model.media.MediaFactory;

public class MnRpcRemotesManager extends RpcRemotesManager {

	private static final String APP_NAME = "morrigan";

	private final MediaFactory mediaFactory;
	private final RpcContentServlet rpcContentServer;

	public MnRpcRemotesManager(final Args args, final MediaFactory mediaFactory, final Config config) throws ArgsException, IOException {
		this(fromArgs(args), mediaFactory, config, args.isPrintAccessLog());
	}

	public MnRpcRemotesManager(final List<RemoteInstance> instances, final MediaFactory mediaFactory, final Config config, final boolean printAccessLog) throws ArgsException, IOException {
		super(instances, config.getConfigDir(), APP_NAME, printAccessLog);
		this.mediaFactory = mediaFactory;
		this.rpcContentServer = new RpcContentServlet(this.rpcClient);
	}

	@Override
	public void start() {
		super.start();

		for (final RemoteInstance ri : this.rpcClient.getRemoteInstances()) {
			final ListRef ref = ListRef.forRpcNode(ri.getLocalIdentifier(), ListRef.RPC_ROOT_NODE_ID);
			final RpcItemCache itemCache = new RpcItemCache();  // this is per-remote to avoid ID clashes.
			this.mediaFactory.addExternalList(new RpcMediaNodeList(ref, "", ri, this.rpcClient, itemCache, this.rpcContentServer, null,
					((RemoteInstanceWithArgs) ri).args.getSortByName()));
		}
	}

	private static Pattern IDENTIFIER_PATTERN = Pattern.compile("^[a-zA-Z0-9-_]+$");

	@VisibleForTesting
	protected static List<RemoteInstance> fromArgs(final Args args) throws ArgsException {
		final Map<String, RemoteInstance> ret = new HashMap<>();
		for (final RemoteArgs arg : args.getRemotes()) {

			if (StringUtils.isBlank(arg.getUrl())) throw new ArgsException("Invalid remote URL: " + arg.getUrl());

			if (StringUtils.isBlank(arg.getLocalName())) throw new ArgsException("Invalid or missing remote name: " + arg.getLocalName());
			if (!IDENTIFIER_PATTERN.matcher(arg.getLocalName()).find()) throw new ArgsException("Invalid remote name: " + arg.getLocalName());

			if (arg.getCollectionName() != null && arg.getCollectionName().length() < 1) throw new ArgsException("Invalid remote collection: " + arg.getCollectionName());

			final RpcTarget target;
			try {
				target = RpcTarget.fromHttpUrl(arg.getUrl());
			}
			catch (final RpcConfigException e) {
				throw new ArgsException(e.getMessage());
			}

			final RemoteInstanceWithArgs ri = new RemoteInstanceWithArgs(arg.getLocalName(), target, arg.getCollectionName(), arg);
			if (ret.put(arg.getLocalName(), ri) != null) throw new ArgsException("Duplicate remote name: " + arg.getLocalName());
		}
		return new ArrayList<>(ret.values());
	}

	private static class RemoteInstanceWithArgs extends RemoteInstance {

		protected final RemoteArgs args;

		public RemoteInstanceWithArgs(final String localIdentifier, final RpcTarget target, final String collectionName, final RemoteArgs args) {
			super(localIdentifier, target, collectionName);
			this.args = args;
		}

	}

}
