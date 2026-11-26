package com.github.TKnudsen.ComplexDataObject.model.io.parsers.numerification;

import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.github.TKnudsen.ComplexDataObject.model.io.parsers.objects.IObjectParser;
import com.github.TKnudsen.ComplexDataObject.model.tools.Threads;

/**
 * <p>
 * Abstract IObjectParser implementation that resolves a numeric value for an
 * arbitrary (typically categorical) input object by looking it up in an
 * internal cache or, if absent, prompting the user via a Swing input dialog.
 * Resolved values are cached so each distinct object is only asked for once per
 * run.
 * </p>
 *
 * <p>
 * Behavior on the background (batch) path: the dialog is shown MODELESS and the
 * caller waits inline for only {@code inlineWaitMillis} before proceeding with
 * the missing value, so an unattended job is never blocked. The dialog stays
 * open and answerable for {@code lateAnswerGraceMillis} (default 12h). Whenever a
 * value is actually entered -- inline OR hours later -- it is delivered to the
 * {@link #setResolvedValueListener(BiConsumer) resolved-value listener}, which is
 * how the owning scoring function persists it back to the same JSON file the
 * other, already-working numerifications live in. This is the fix for the two
 * historical defects: nothing was ever persisted (fresh JVMs re-prompted
 * forever), and a timed-out dialog was orphaned (a late answer was written into
 * an object nobody read).
 * </p>
 *
 * <p>
 * On the Event Dispatch Thread (an interactive application) the dialog is shown
 * modally and synchronously, since a human is present.
 * </p>
 *
 * <p>
 * In a truly headless JVM (no display) no dialog is shown: the missing value is
 * used and the missing category is logged.
 * </p>
 */
public abstract class NumerificationInputDialogFunction<T extends Number>
		implements IObjectParser<T>, INumerificationInput<Object, T> {

	/** Dialogs currently awaiting a (possibly late) human answer, across all instances. */
	private static final Set<JDialog> OPEN_DIALOGS = ConcurrentHashMap.newKeySet();

	/** Default inline wait before a batch job proceeds with the missing value: 30s. */
	public static final long DEFAULT_INLINE_WAIT_MS = 30_000L;

	/** Default time an unanswered dialog stays open and answerable: 12h. */
	public static final long DEFAULT_LATE_ANSWER_GRACE_MS = 12L * 60L * 60L * 1000L;

	protected Map<Object, T> numerificationLookup = new HashMap<Object, T>();

	/**
	 * How long {@link #apply(Object)} blocks inline on the background path before it
	 * returns the missing value (the dialog stays open regardless). Behavioral
	 * config, not persisted data.
	 */
	@JsonIgnore
	private final long inlineWaitMillis;

	/** How long an unanswered dialog remains open and answerable. */
	@JsonIgnore
	private long lateAnswerGraceMillis = DEFAULT_LATE_ANSWER_GRACE_MS;

	/**
	 * Notified {@code (object, value)} whenever a dialog resolves a real
	 * (non-missing) value, inline or late. The owner uses this to persist the new
	 * entry where the other numerifications live.
	 */
	@JsonIgnore
	private volatile BiConsumer<Object, T> resolvedValueListener;

	@SuppressWarnings("unused")
	private NumerificationInputDialogFunction() {
		this(DEFAULT_INLINE_WAIT_MS);
	}

	/**
	 * @param inlineWaitMillis how long the background path waits inline for an answer
	 *                         before proceeding with the missing value; the dialog
	 *                         stays open and answerable regardless
	 */
	public NumerificationInputDialogFunction(long inlineWaitMillis) {
		this.inlineWaitMillis = inlineWaitMillis;
	}

	protected abstract T missingValueIdentifier();

	protected abstract T parseValue(Object o);

	/**
	 * Registers the listener notified when a real value is entered (inline or late).
	 *
	 * @param listener the resolved-value listener, or null to clear it
	 */
	public void setResolvedValueListener(BiConsumer<Object, T> listener) {
		this.resolvedValueListener = listener;
	}

	/**
	 * @param millis how long an unanswered dialog stays open and answerable
	 */
	public void setLateAnswerGraceMillis(long millis) {
		this.lateAnswerGraceMillis = millis;
	}

	@Override
	public T apply(Object t) {
		if (t == null)
			return missingValueIdentifier();

		T existing = numerificationLookup.get(t);
		if (existing != null)
			return existing;

		// No display at all: never block a headless job on a dialog it can never show.
		if (GraphicsEnvironment.isHeadless()) {
			System.out.println("NumerificationInputDialogFunction: headless JVM, no value for category [" + t
					+ "] -- using the missing value.");
			T missing = missingValueIdentifier();
			numerificationLookup.put(t, missing);
			return missing;
		}

		System.out.println("NumerificationInputDialogFunction: number needed for category " + t);
		T resolved = retrieveNumber(t);
		// Cache so the same category is not asked again this run; a real value may also
		// arrive later via the still-open dialog and overwrite this placeholder.
		numerificationLookup.put(t, resolved == null ? missingValueIdentifier() : resolved);
		return numerificationLookup.get(t);
	}

	private boolean isMissing(T value) {
		return value == null || value.equals(missingValueIdentifier());
	}

	/** Caches a resolved value and, when it is a real value, notifies the listener. */
	private void storeAndNotify(Object key, T value) {
		numerificationLookup.put(key, value == null ? missingValueIdentifier() : value);
		if (isMissing(value))
			return;
		BiConsumer<Object, T> listener = resolvedValueListener;
		if (listener != null) {
			try {
				listener.accept(key, value);
			} catch (RuntimeException e) {
				System.err.println("NumerificationInputDialogFunction: resolved-value listener failed for ["
						+ key + "]: " + e.getMessage());
			}
		}
	}

	private T retrieveNumber(Object t) {
		if (SwingUtilities.isEventDispatchThread()) {
			// Interactive path: a human is at the EDT right now, so show a modal dialog
			// synchronously (it pumps its own nested event loop) and return the answer.
			return showModalOnEdt(t);
		}

		// Background/batch path: show a MODELESS dialog so (a) several can be open at
		// once and (b) the batch thread is never blocked. Wait inline only briefly; if
		// unanswered, proceed with the missing value but LEAVE THE DIALOG OPEN so a late
		// human answer still persists via the resolved-value listener.
		AtomicBoolean answered = new AtomicBoolean(false);
		AtomicReference<T> valueRef = new AtomicReference<T>();

		SwingUtilities.invokeLater(() -> showModelessDialog(t, answered, valueRef));

		long start = System.currentTimeMillis();
		while (!answered.get() && System.currentTimeMillis() - start < inlineWaitMillis)
			Threads.sleep(250);

		if (answered.get()) {
			T v = valueRef.get();
			return v == null ? missingValueIdentifier() : v;
		}

		// Not answered inline: proceed now. The open dialog's property listener will
		// call storeAndNotify when (if) the human answers later.
		return missingValueIdentifier();
	}

	/** Interactive, EDT-only path: modal, synchronous, returns the entered value. */
	private T showModalOnEdt(Object t) {
		JFrame frame = new JFrame();
		frame.setAlwaysOnTop(true);
		try {
			String inputValue = JOptionPane.showInputDialog(frame, "User input required for object [" + t
					+ "]. Please input a numerical value; 0,5 for zero point five.");
			T parsed = parseEntered(inputValue);
			storeAndNotify(t, parsed);
			return parsed;
		} finally {
			frame.dispose();
		}
	}

	/** Builds and shows a modeless dialog with a late-answer grace timer. EDT only. */
	private void showModelessDialog(Object t, AtomicBoolean answered, AtomicReference<T> valueRef) {
		JFrame owner = new JFrame();
		owner.setAlwaysOnTop(true);

		JOptionPane pane = new JOptionPane("User input required for object [" + t
				+ "]. Please input a numerical value; 0,5 for zero point five.", JOptionPane.QUESTION_MESSAGE,
				JOptionPane.OK_CANCEL_OPTION);
		pane.setWantsInput(true);

		JDialog dialog = pane.createDialog(owner, "Input");
		dialog.setModal(false);
		dialog.setAlwaysOnTop(true);
		OPEN_DIALOGS.add(dialog);

		// Auto-close once the grace period elapses, if still unanswered.
		int graceMs = (int) Math.min(lateAnswerGraceMillis, Integer.MAX_VALUE);
		Timer autoClose = new Timer(graceMs, e -> closeDialog(dialog, owner));
		autoClose.setRepeats(false);
		autoClose.start();

		pane.addPropertyChangeListener(evt -> {
			String prop = evt.getPropertyName();
			if (!JOptionPane.VALUE_PROPERTY.equals(prop) && !JOptionPane.INPUT_VALUE_PROPERTY.equals(prop))
				return;

			Object selection = pane.getValue();
			// Fired during setup before the user acted on a button: ignore.
			if (selection == JOptionPane.UNINITIALIZED_VALUE || selection == null)
				return;

			autoClose.stop();

			T parsed = missingValueIdentifier();
			if (Integer.valueOf(JOptionPane.OK_OPTION).equals(selection)) {
				T entered = parseEntered(pane.getInputValue());
				if (!isMissing(entered))
					parsed = entered;
			}

			valueRef.set(parsed);
			storeAndNotify(t, parsed);
			answered.set(true);
			closeDialog(dialog, owner);
		});

		dialog.setVisible(true); // modeless: returns immediately
	}

	/** Parses raw dialog input into T, returning the missing value on empty/invalid input. */
	private T parseEntered(Object inputValue) {
		if (inputValue == null || JOptionPane.UNINITIALIZED_VALUE.equals(inputValue))
			return missingValueIdentifier();
		String raw = inputValue.toString().trim();
		if (raw.isEmpty())
			return missingValueIdentifier();
		raw = raw.replace(".", ",");
		T value = parseValue(raw);
		return value == null ? missingValueIdentifier() : value;
	}

	private static void closeDialog(JDialog dialog, JFrame owner) {
		OPEN_DIALOGS.remove(dialog);
		dialog.setVisible(false);
		dialog.dispose();
		if (owner != null)
			owner.dispose();
	}

	// ==================== open-dialog lifecycle (for batch launchers) ====================

	/**
	 * @return the number of numerification dialogs currently open and awaiting an answer
	 */
	public static int openDialogCount() {
		return OPEN_DIALOGS.size();
	}

	/**
	 * Blocks until no numerification dialog remains open, or the timeout elapses.
	 * Lets a human answer still-open prompts (each answer persists) before a batch
	 * launcher exits, without leaving the process alive indefinitely.
	 *
	 * @param timeoutMillis maximum time to wait
	 */
	public static void awaitOpenDialogs(long timeoutMillis) {
		long start = System.currentTimeMillis();
		while (!OPEN_DIALOGS.isEmpty() && System.currentTimeMillis() - start < timeoutMillis)
			Threads.sleep(1000);
	}

	/** Disposes any still-open dialogs, e.g. immediately before a forced process exit. */
	public static void disposeOpenDialogs() {
		for (JDialog dialog : new ArrayList<JDialog>(OPEN_DIALOGS)) {
			OPEN_DIALOGS.remove(dialog);
			try {
				SwingUtilities.invokeLater(() -> {
					dialog.setVisible(false);
					dialog.dispose();
				});
			} catch (RuntimeException ignore) {
				// best effort before exit
			}
		}
	}

	@Override
	public T addNumerification(Object object, T value) {
		return numerificationLookup.put(object, value);
	}

	public Map<Object, T> getNumerificationLookup() {
		return Collections.unmodifiableMap(numerificationLookup);
	}
}
