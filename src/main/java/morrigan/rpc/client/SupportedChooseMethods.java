package morrigan.rpc.client;

import java.util.ArrayList;
import java.util.List;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;

import io.grpc.StatusRuntimeException;
import mediatoad.rpc.MediaGrpc.MediaBlockingStub;
import mediatoad.rpc.MediaToadProto.AboutReply;
import mediatoad.rpc.MediaToadProto.AboutRequest;
import mediatoad.rpc.MediaToadProto.ChooseMethod;
import morrigan.player.PlaybackOrder;

public class SupportedChooseMethods {

	private final MediaBlockingStub stub;
	private final Supplier<List<PlaybackOrder>> supplier;

	public SupportedChooseMethods(final MediaBlockingStub stub) {
		this.stub = stub;
		this.supplier = Suppliers.memoize(new MethodSupplier());
	}

	public List<PlaybackOrder> get() {
		return this.supplier.get();
	}

	private class MethodSupplier implements Supplier<List<PlaybackOrder>> {
		@Override
		public List<PlaybackOrder> get() {
			final AboutReply about;
			try {
				about = SupportedChooseMethods.this.stub.about(AboutRequest.newBuilder().build());
			}
			catch (final StatusRuntimeException e) {
				throw new IllegalStateException("about() RPC failed: " + e.toString(), e);
			}

			final List<PlaybackOrder> ret = new ArrayList<>();
			for (final ChooseMethod cm : about.getSupportedChooseMethodList()) {
				final PlaybackOrder po = EnumMapper.ORDER_RPC_TO_MN.get(cm);
				if (po != null) ret.add(po);
			}
			if (ret.size() < 1) ret.add(PlaybackOrder.UNSPECIFIED);
			return List.copyOf(ret);
		}
	}

}
