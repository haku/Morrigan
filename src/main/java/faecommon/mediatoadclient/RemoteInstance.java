package faecommon.mediatoadclient;

import java.util.Objects;

import faecommon.rpc.RpcTarget;

public class RemoteInstance {

	private final String localIdentifier;
	private final RpcTarget target;
	private final String collectionName;

	public RemoteInstance(final String localIdentifier, final RpcTarget target, final String collectionName) {
		this.localIdentifier = localIdentifier;
		this.target = target;
		this.collectionName = collectionName;
	}

	public String getLocalIdentifier() {
		return this.localIdentifier;
	}

	public RpcTarget getTarget() {
		return this.target;
	}

	public String getCollectionName() {
		return this.collectionName;
	}

	@Override
	public String toString() {
		return String.format("RemoteInstance{%s, %s, %s}", this.localIdentifier, this.target, this.collectionName);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.localIdentifier, this.target, this.collectionName);
	}

	@Override
	public boolean equals(final Object obj) {
		if (obj == null) return false;
		if (this == obj) return true;
		if (!(obj instanceof RemoteInstance)) return false;
		final RemoteInstance that = (RemoteInstance) obj;
		return Objects.equals(this.target, that.target)
				&& Objects.equals(this.localIdentifier, that.localIdentifier)
				&& Objects.equals(this.collectionName, that.collectionName);
	}

}
