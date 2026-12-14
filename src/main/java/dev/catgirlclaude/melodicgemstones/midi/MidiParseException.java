package dev.catgirlclaude.melodicgemstones.midi;

public class MidiParseException extends Exception {
	public MidiParseException(String message) {
		super(message);
	}

	public MidiParseException(String message, Throwable cause) {
		super(message, cause);
	}
}
