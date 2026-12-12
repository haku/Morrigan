package faecommon.mediatoadclient;

import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import faecommon.rpc.RpcTarget;
import io.grpc.CallCredentials;
import io.grpc.ConnectivityState;
import io.grpc.ManagedChannel;
import mediatoad.rpc.MediaGrpc;
import mediatoad.rpc.MediaGrpc.MediaBlockingStub;

public class RpcClient {

	private final List<RemoteInstance> remoteInstances;
	private final Map<RpcTarget, ManagedChannel> managedChannels = new ConcurrentHashMap<>();
	private final Map<String, MediaBlockingStub> mediaBlockingStubs = new ConcurrentHashMap<>();
	private final CallCredentials callCredentials;

	public RpcClient(final List<RemoteInstance> remoteInstances, CallCredentials callCredentials) {
		this.remoteInstances = remoteInstances;
		this.callCredentials = callCredentials;
	}

	public void start() {
		for (final RemoteInstance ri : this.remoteInstances) {
			startChannel(ri);
		}
	}

	public void shutdown() {
		for (final Entry<RpcTarget, ManagedChannel> e : this.managedChannels.entrySet()) {
			e.getValue().shutdown();
		}

		for (final Entry<RpcTarget, ManagedChannel> e : this.managedChannels.entrySet()) {
			try {
				e.getValue().awaitTermination(30, TimeUnit.SECONDS);
			}
			catch (final InterruptedException e1) {
				// oh well we tried.
			}
		}
	}

	public List<RemoteInstance> getRemoteInstances() {
		return this.remoteInstances;
	}

	public MediaBlockingStub getMediaBlockingStub(final RemoteInstance ri) {
		return this.getMediaBlockingStub(ri.getLocalIdentifier());
	}

	public ConnectivityState makeChannelReady(final RemoteInstance ri) {
		final ManagedChannel channel = this.managedChannels.get(ri.getTarget());
		if (channel == null) throw new IllegalArgumentException("No channel found for: " + ri.getTarget());
		return channel.getState(true);
	}

	public MediaBlockingStub getMediaBlockingStub(final String rid) {
		final MediaBlockingStub stub = this.mediaBlockingStubs.get(rid);
		if (stub == null) throw new IllegalArgumentException("No stub found for: " + rid);
		return stub
				.withCallCredentials(this.callCredentials)
				.withDeadlineAfter(1, TimeUnit.MINUTES);
	}

	private void startChannel(final RemoteInstance ri) {
		ManagedChannel channel = this.managedChannels.get(ri.getTarget());
		if (channel == null) {
			channel = ri.getTarget().buildChannel();
			this.managedChannels.put(ri.getTarget(), channel);
		}

		final MediaBlockingStub dupe = this.mediaBlockingStubs.put(ri.getLocalIdentifier(), MediaGrpc.newBlockingStub(channel));
		if (dupe != null) throw new IllegalStateException("Duplicate remote name: " + ri.getLocalIdentifier());
	}

}
