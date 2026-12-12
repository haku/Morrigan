package morrigan.util;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

public class ExponentialBackoff {

	private final Duration initialDelay;
	private final Duration maxDelay;
	private int attempt = 0;

	public ExponentialBackoff(final Duration initialDelay, final Duration maxDelay) {
		this.initialDelay = initialDelay;
		this.maxDelay = maxDelay;
	}

	public Duration getDelay() {
		long delay = Math.min(
				this.initialDelay.toMillis() * (1L << Math.min(this.attempt, 30)),
				this.maxDelay.toMillis());
		this.attempt += 1;
		delay = ThreadLocalRandom.current().nextLong((long) (delay * 0.9), (long) (delay * 1.1));
		return Duration.ofMillis(delay);
	}

}
