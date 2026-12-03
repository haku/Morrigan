package morrigan.rpc.client;

import java.io.IOException;
import java.util.List;

import faecommon.mediatoadclient.RemoteInstance;
import faecommon.mediatoadclient.RpcRemotesManager;
import morrigan.Args;
import morrigan.Args.ArgsException;
import morrigan.config.Config;
import morrigan.model.media.ListRef;
import morrigan.model.media.MediaFactory;

public class MnRpcRemotesManager extends RpcRemotesManager {

	private static final String APP_NAME = "morrigan";

	private final MediaFactory mediaFactory;
	private final RpcContentServlet rpcContentServer;

	public MnRpcRemotesManager(final Args args, final MediaFactory mediaFactory, final Config config) throws ArgsException, IOException {
		this(MnRemoteInstances.fromArgs(args), mediaFactory, config, args.isPrintAccessLog());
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
			this.mediaFactory.addExternalList(new RpcMediaNodeList(ref, "", ri, this.rpcClient, itemCache, this.rpcContentServer));
		}
	}

}
