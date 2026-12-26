package dev.hookline.receiver;

public enum ReceiverMode {
	FAST(0, 204),
	FAIL(0, 503),
	SLOW(750, 204),
	HANG(5_000, 204);

	private final int delayMs;
	private final int status;

	ReceiverMode(int delayMs, int status) {
		this.delayMs = delayMs;
		this.status = status;
	}

	public int delayMs() {
		return delayMs;
	}

	public int status() {
		return status;
	}
}
