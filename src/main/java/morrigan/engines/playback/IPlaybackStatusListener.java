package morrigan.engines.playback;

import morrigan.engines.playback.IPlaybackEngine.PlayState;

public interface IPlaybackStatusListener {

	void statusChanged (PlayState state, boolean isEndOfTrack);

	void positionChanged (long positionSeconds);

	void durationChanged (int durationSeconds);

	void onError (Exception e);

}
