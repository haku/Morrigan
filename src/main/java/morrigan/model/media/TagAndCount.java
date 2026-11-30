package morrigan.model.media;

public class TagAndCount {

	private final MediaTag tag;
	private final int count;

	public TagAndCount(MediaTag tag, int count) {
		this.tag = tag;
		this.count = count;
	}

	public MediaTag getTag() {
		return this.tag;
	}

	public int getCount() {
		return this.count;
	}

	public String getUiString() {
		return String.format("%s (%s)", this.tag.getTag(), this.count);
	}

}
