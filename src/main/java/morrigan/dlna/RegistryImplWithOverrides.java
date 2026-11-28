package morrigan.dlna;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListSet;

import org.jupnp.UpnpService;
import org.jupnp.model.gena.LocalGENASubscription;
import org.jupnp.model.gena.RemoteGENASubscription;
import org.jupnp.model.resource.Resource;
import org.jupnp.registry.RegistryImpl;

public class RegistryImplWithOverrides extends RegistryImpl {

	private final Map<String, Resource<?>> pathToResource;

	public RegistryImplWithOverrides (final UpnpService upnpService, final Map<String, Resource<?>> pathToResource) {
		super(upnpService);
		if (pathToResource == null) throw new NullPointerException();
		this.pathToResource = pathToResource;
	}

	@Override
	public synchronized Resource getResource (final URI pathQuery) throws IllegalArgumentException {
		final Resource<?> res = this.pathToResource.get(pathQuery.getPath());
		if (res != null) return res;
		return super.getResource(pathQuery);
	}

	private final Set<String> localSubscriptionIds = new ConcurrentSkipListSet<>();
	private final Set<String> remoteSubscriptionIds = new ConcurrentSkipListSet<>();

	@Override
	public void addLocalSubscription(final LocalGENASubscription subscription) {
		super.addLocalSubscription(subscription);
		this.localSubscriptionIds.add(subscription.getSubscriptionId());
	}

	@Override
	public boolean removeLocalSubscription(final LocalGENASubscription subscription) {
		this.localSubscriptionIds.remove(subscription.getSubscriptionId());
		return super.removeLocalSubscription(subscription);
	}

	@Override
	public void addRemoteSubscription(final RemoteGENASubscription subscription) {
		super.addRemoteSubscription(subscription);
		this.remoteSubscriptionIds.add(subscription.getSubscriptionId());
	}

	@Override
	public void removeRemoteSubscription(final RemoteGENASubscription subscription) {
		this.remoteSubscriptionIds.remove(subscription.getSubscriptionId());
		super.removeRemoteSubscription(subscription);
	}

	public List<LocalGENASubscription> getLocalSubscriptions() {
		final List<LocalGENASubscription> ret = new ArrayList<>();
		for (final String id : this.localSubscriptionIds) {
			final LocalGENASubscription sub = getLocalSubscription(id);
			if (sub != null) ret.add(sub);
		}
		return ret;
	}

	public List<RemoteGENASubscription> getRemoteSubscriptions() {
		final List<RemoteGENASubscription> ret = new ArrayList<>();
		for (final String id : this.remoteSubscriptionIds) {
			final RemoteGENASubscription sub = getRemoteSubscription(id);
			if (sub != null) ret.add(sub);
		}
		return ret;
	}

}