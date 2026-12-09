package morrigan.rpc.client;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import faecommon.mediatoadclient.RemoteInstance;
import faecommon.rpc.RpcTarget;
import morrigan.Args;
import morrigan.Args.RemoteArgs;

public class MnRpcRemotesManagerTest {

	@Test
	public void itParsesRemotes() throws Exception {
		final List<RemoteArgs> input = List.of(
				new RemoteArgs("http://example.com", "my-http-name", null),
				new RemoteArgs("https://example.com", "my-https-name", null),
				new RemoteArgs("https://example.com:12345", "my-name_with-port", null),
				new RemoteArgs("https://example.com", "my-name_with-collection", "my collection")
		);

		final List<RemoteInstance> expected = Arrays.asList(
				new RemoteInstance("my-http-name", new RpcTarget("dns:///example.com:80/", true), null),
				new RemoteInstance("my-https-name", new RpcTarget("dns:///example.com:443/", false), null),
				new RemoteInstance("my-name_with-port", new RpcTarget("dns:///example.com:12345/", false), null),
				new RemoteInstance("my-name_with-collection", new RpcTarget("dns:///example.com:443/", false), "my collection"));

		final Args args = mock(Args.class);
		when(args.getRemotes()).thenReturn(input);
		assertEquals(expected, MnRpcRemotesManager.fromArgs(args));
	}

}
