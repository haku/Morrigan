package morrigan.server;

import java.io.IOException;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.net.InetAddress;
import java.net.URL;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.lang3.StringUtils;
import org.jupnp.UpnpService;
import org.jupnp.binding.xml.DescriptorBindingException;
import org.jupnp.binding.xml.DeviceDescriptorBinder;
import org.jupnp.model.ValidationException;
import org.jupnp.model.gena.LocalGENASubscription;
import org.jupnp.model.gena.RemoteGENASubscription;
import org.jupnp.model.meta.Device;
import org.jupnp.model.meta.DeviceDetails;
import org.jupnp.model.meta.RemoteDevice;
import org.jupnp.model.meta.RemoteDeviceIdentity;
import org.jupnp.model.types.UDN;
import org.jupnp.protocol.RetrieveRemoteDescriptors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.collect.ImmutableTable;
import com.google.common.collect.ImmutableTable.Builder;

import morrigan.dlna.DlnaService;
import morrigan.dlna.RegistryImplWithOverrides;
import morrigan.dlna.players.AbstractDlnaPlayer;
import morrigan.util.AsciiTable;
import morrigan.util.StringHelper;
import morrigan.util.httpclient.HttpClient;
import morrigan.util.httpclient.HttpResponse;
import morrigan.util.httpclient.HttpStreamHandlerException;

public class DlnaCtlServlet extends HttpServlet {

	public static final String CONTEXTPATH = "/dlnactl";
	private static final Logger LOG = LoggerFactory.getLogger(DlnaCtlServlet.class);
	private static final long serialVersionUID = 2570344797123881402L;

	private final DlnaService dlnaSvs;

	public DlnaCtlServlet(final DlnaService dlnaSvs) {
		this.dlnaSvs = dlnaSvs;
	}

	@SuppressWarnings("resource")
	@Override
	protected void doGet(final HttpServletRequest req, final HttpServletResponse resp) throws ServletException, IOException {
		resp.setContentType("text/plain;charset=utf-8");
		final PrintWriter w = resp.getWriter();
		printRemotePlayersTable(w);
		w.println();
		printLocalSubscriptionsTable(w);
		w.println();
		printRemoteSubscriptionsTable(w);
	}

	private void printRemotePlayersTable(final PrintWriter w) {
		final Builder<Integer, String, Object> table = ImmutableTable.builder();
		int i = 0;
		for (final AbstractDlnaPlayer p : this.dlnaSvs.getPlayerHolder().getPlayers()) {
			final Integer row = Integer.valueOf(i++);
			final RemoteDevice d = p.getRemoteService().getDevice();

			if (d.getIdentity() instanceof RemoteDeviceIdentity) {
				final RemoteDeviceIdentity rdi = d.getIdentity();
				table.put(row, "DescriptorURL", String.valueOf(rdi.getDescriptorURL()));
			}

			table.put(row, "UID", p.getUid());

			final DeviceDetails dd = d.getDetails();
			if (dd.getPresentationURI() != null) table.put(row, "PresentationURI", String.valueOf(dd.getPresentationURI()));
		}
		w.println("Remote Players:");
		AsciiTable.printTable(table.build(), w);
	}

	private void printLocalSubscriptionsTable(final PrintWriter w) {
		final Field lastSentTimestampField;
		try {
			lastSentTimestampField = LocalGENASubscription.class.getDeclaredField("lastSentTimestamp");
			lastSentTimestampField.setAccessible(true);
		}
		catch (NoSuchFieldException | SecurityException e) {
			throw new IllegalStateException(e);
		}

		final Builder<Integer, String, Object> table = ImmutableTable.builder();
		int i = 0;
		for (final LocalGENASubscription sub : ((RegistryImplWithOverrides) this.dlnaSvs.getUpnpService().getRegistry()).getLocalSubscriptions()) {
			final Integer row = Integer.valueOf(i++);
			table.put(row, "Sub ID", StringHelper.removeStart(sub.getSubscriptionId(), "uuid:"));
			table.put(row, "Seq", sub.getCurrentSequence());
			table.put(row, "ReqDur", sub.getRequestedDurationSeconds());
			table.put(row, "ActDur", sub.getActualDurationSeconds());
			table.put(row, "Svc", sub.getService().getServiceId().getId());

			final Device<?, ?, ?> d = sub.getService().getDevice();
			table.put(row, "Name", deviceName(d));
			table.put(row, "UDN", d.getIdentity().getUdn().getIdentifierString());

			final List<URL> urls = sub.getCallbackURLs();
			table.put(row, "Callback URLs", urls == null ? "" : urls.stream().map(u -> u.toString()).collect(Collectors.joining(", ")));

			try {
				@SuppressWarnings("unchecked")
				final Map<String, Long> lastSentTimestamp = (Map<String, Long>) lastSentTimestampField.get(sub);
				final Long lastChanged = lastSentTimestamp.get("LastChange");
				if (lastChanged != null) table.put(row, "LastChange Sent", DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(lastChanged)));
			}
			catch (final IllegalAccessException e) {
				throw new IllegalStateException(e);
			}

//			table.put(row, "CurrentValues", sub.getCurrentValues());
		}
		w.println("Local Subscriptions:");
		AsciiTable.printTable(table.build(), w);
	}

	private void printRemoteSubscriptionsTable(final PrintWriter w) {
		final Builder<Integer, String, Object> table = ImmutableTable.builder();
		int i = 0;
		for (final RemoteGENASubscription sub : ((RegistryImplWithOverrides) this.dlnaSvs.getUpnpService().getRegistry()).getRemoteSubscriptions()) {
			final Integer row = Integer.valueOf(i++);
			table.put(row, "Sub ID", StringHelper.removeStart(sub.getSubscriptionId(), "uuid:"));
			table.put(row, "Seq", sub.getCurrentSequence());
			table.put(row, "ReqDur", sub.getRequestedDurationSeconds());
			table.put(row, "ActDur", sub.getActualDurationSeconds());
			table.put(row, "Event URL", sub.getEventSubscriptionURL());
			table.put(row, "Svc", sub.getService().getServiceId().getId());

			final Device<?, ?, ?> d = sub.getService().getDevice();
			table.put(row, "Name", deviceName(d));
			table.put(row, "UDN", d.getIdentity().getUdn().getIdentifierString());

//			table.put(row, "CurrentValues", sub.getCurrentValues());
		}
		w.println("Remote Subscriptions:");
		AsciiTable.printTable(table.build(), w);
	}

	private static String deviceName(final Device<?, ?, ?> d) {
		String title = d.getDetails().getFriendlyName();
		if (StringUtils.isBlank(title)) title = d.getDisplayString();
		return title;
	}

	@Override
	protected void doPost(final HttpServletRequest req, final HttpServletResponse resp) throws ServletException, IOException {
		if ("addrenderer".equalsIgnoreCase(req.getParameter("action"))) {
			addRenderer(req, resp);
		}
		else {
			ServletHelper.error(resp, HttpServletResponse.SC_BAD_REQUEST, "Invalid action.");
		}
	}

	private void addRenderer(final HttpServletRequest req, final HttpServletResponse resp) throws ServletException {
		try {
			addRendererOrThrow(req, resp);
		}
		catch (ServletException | ValidationException | DescriptorBindingException | IOException | HttpStreamHandlerException e) {
			throw new ServletException(e);
		}
	}

	private void addRendererOrThrow(final HttpServletRequest req, final HttpServletResponse resp) throws ServletException, ValidationException, DescriptorBindingException, IOException, HttpStreamHandlerException {
		// eg "http://100.123.456.2:12345/dev/aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee/desc"
		final String devDescUrlStr = ServletHelper.readRequiredParam(req, resp, "descurl", 10);
		if (devDescUrlStr == null) return;
		final URL devDescUrl = new URL(devDescUrlStr);

		// only used by ProtocolFactoryImpl.createSendingSubscribe()?
		// likely also needed to make media URLs that the renderer can access.
		final String discoveredOnLocalAddrStr = ServletHelper.readRequiredParam(req, resp, "localaddr", 10);
		if (discoveredOnLocalAddrStr == null) return;
		final InetAddress discoveredOnLocalAddr = InetAddress.getByName(discoveredOnLocalAddrStr);

		LOG.info("Fetching descriptor XML: {}", devDescUrl);
		final HttpResponse descResp = HttpClient.doHttpRequest(devDescUrl);
		if (descResp.getCode() != 200) throw new IOException("HTTP " + descResp.getCode() + " while fetching: " + devDescUrl);
		final String descXml = descResp.getBody();

		final UDN udn = null;  // This might not be needed other than for validation?  UDA10DeviceDescriptorBinderImpl reads it from descXml.
		final Integer maxAgeSeconds = 60;
		final byte[] ifaceMacAddr = null;  // only used for wake on LAN?

		final RemoteDeviceIdentity rdi = new RemoteDeviceIdentity(udn, maxAgeSeconds, devDescUrl, ifaceMacAddr, discoveredOnLocalAddr);
		final RemoteDevice undescribedDev = new RemoteDevice(rdi);

		final UpnpService upnpService = this.dlnaSvs.getUpnpService();
		final DeviceDescriptorBinder deviceDescriptorBinder = upnpService.getConfiguration().getDeviceDescriptorBinderUDA10();
		final RemoteDevice describedDev = deviceDescriptorBinder.describe(undescribedDev, descXml);
		upnpService.getConfiguration().getAsyncProtocolExecutor().execute(new RetrieveRemoteDescriptors(upnpService, describedDev));
	}

}
