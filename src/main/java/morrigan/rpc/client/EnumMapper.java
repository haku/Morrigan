package morrigan.rpc.client;

import java.util.Map;
import java.util.stream.Collectors;

import mediatoad.rpc.MediaToadProto.ChooseMethod;
import mediatoad.rpc.MediaToadProto.SortField;
import morrigan.model.media.SortColumn;
import morrigan.player.PlaybackOrder;

public class EnumMapper {

	public static Map<SortColumn, SortField> SORT_MN_TO_RPC = Map.of(
			SortColumn.UNSPECIFIED, SortField.UNSPECIFIED_ORDER,
			SortColumn.FILE_PATH, SortField.FILE_PATH,
			SortColumn.DATE_ADDED, SortField.DATE_ADDED,
			SortColumn.DURATION, SortField.DURATION,
			SortColumn.DATE_LAST_PLAYED, SortField.LAST_PLAYED,
			SortColumn.START_COUNT, SortField.PLAYBACK_STARTED,
			SortColumn.END_COUNT, SortField.PLAYBACK_COMPLETED);

	public static Map<SortField, SortColumn> SORT_RPC_TO_MN = SORT_MN_TO_RPC.entrySet().stream()
			.collect(Collectors.toUnmodifiableMap(Map.Entry::getValue, Map.Entry::getKey));

	public static Map<PlaybackOrder, ChooseMethod> ORDER_MN_TO_RPC = Map.of(
			PlaybackOrder.RANDOM, ChooseMethod.RANDOM,
			PlaybackOrder.BYLASTPLAYED, ChooseMethod.LESS_RECENT,
			PlaybackOrder.BYSTARTCOUNT, ChooseMethod.LESS_PLAYED,
			PlaybackOrder.BYSTARTCOUNT_EXP, ChooseMethod.LESS_PLAYED_2);

	public static Map<ChooseMethod, PlaybackOrder> ORDER_RPC_TO_MN = ORDER_MN_TO_RPC.entrySet().stream()
			.collect(Collectors.toUnmodifiableMap(Map.Entry::getValue, Map.Entry::getKey));

}
