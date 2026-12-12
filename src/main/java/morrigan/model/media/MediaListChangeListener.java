package morrigan.model.media;


/**
 * For efficiency reasons, events may be called with null arguments
 * if object representations are not readily available at the time
 * the event is fired.
 * A null argument does not mean no event as occurred.
 */
public interface MediaListChangeListener {

	void eventMessage (String msg);

	void dirtyStateChanged (DirtyState oldState, DirtyState newState);

	void mediaListRead ();
	void mediaItemsAdded (MediaItem... items);
	void mediaItemsRemoved (MediaItem... items);
	void mediaItemsUpdated (MediaItem... items);
	void mediaItemsForceReadRequired (MediaItem... items);

	public static class Blank implements MediaListChangeListener {

		@Override
		public void eventMessage(String msg) {
		}

		@Override
		public void dirtyStateChanged(DirtyState oldState, DirtyState newState) {
		}

		@Override
		public void mediaListRead() {
		}

		@Override
		public void mediaItemsAdded(MediaItem... items) {
		}

		@Override
		public void mediaItemsRemoved(MediaItem... items) {
		}

		@Override
		public void mediaItemsUpdated(MediaItem... items) {
		}

		@Override
		public void mediaItemsForceReadRequired(MediaItem... items) {
		}

	}

}
