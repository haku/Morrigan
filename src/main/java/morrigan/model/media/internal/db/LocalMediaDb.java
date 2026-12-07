package morrigan.model.media.internal.db;

import morrigan.model.exceptions.MorriganException;
import morrigan.model.media.MediaList;

// TODO merge into parent class
public class LocalMediaDb extends AbstractMediaDb {

	protected LocalMediaDb (final String listName, final MediaDbConfig config) {
		super(config.toListRef(), listName, config);
	}

	@Override
	public boolean canMakeView() {
		return true;
	}

	@Override
	public MediaList makeView(String filter) throws MorriganException {
		return LocalMediaDbFactory.getView(getDbPath(), filter);
	}

}
