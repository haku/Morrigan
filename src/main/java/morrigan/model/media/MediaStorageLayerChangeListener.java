package morrigan.model.media;

import java.io.File;
import java.util.List;


public interface MediaStorageLayerChangeListener {
//	- - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - -

	void eventMessage (String msg);

	void propertySet (String key, String value);

	void mediaItemAdded (String filePath);
	void mediaItemsAdded (List<File> filePaths);
	void mediaItemRemoved (String filePath);
	void mediaItemUpdated (MediaItem item);

	void mediaItemTagAdded (MediaItem item, String tag, MediaTagType type, MediaTagClassification mtc);
	void mediaItemTagsMoved (MediaItem fromItem, MediaItem toItem);
	void mediaItemTagRemoved (MediaItem item, MediaTag tag);
	void mediaItemTagsCleared (MediaItem item);

//	- - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - - -
}
