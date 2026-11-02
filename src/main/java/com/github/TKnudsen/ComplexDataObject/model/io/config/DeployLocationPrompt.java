package com.github.TKnudsen.ComplexDataObject.model.io.config;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import com.github.TKnudsen.ComplexDataObject.model.tools.FileTools;

/**
 * Interactive, one-time capture of a deployment directory for the {@link ConfigResolver}
 * pointer store, shared by the shared deployment root and each application's own deploy
 * directory. When a directory is unknown it asks the user to point at it once, then
 * remembers the choice under its key in {@link ConfigResolver#DEPLOY_POINTER} so no
 * further runs prompt.
 *
 * <p>
 * The dialog is deliberately self-descriptive (what is missing, what the folder is, that
 * the answer is remembered per machine) so the same setup can be repeated on another
 * machine without prior knowledge. It never prompts in a headless JVM or when
 * {@value #NO_PROMPT_PROPERTY} is set, so batch and scheduled processes fail fast with a
 * logged message instead of blocking on a dialog that no one can answer.
 * </p>
 *
 * @version 1.1
 * @since 2026
 */
public final class DeployLocationPrompt {

	private static final Logger LOG = Logger.getLogger(DeployLocationPrompt.class.getName());

	/** System property that suppresses the dialog (set it for batch/scheduled runs). */
	public static final String NO_PROMPT_PROPERTY = "tknudsen.config.nointeractive";

	private DeployLocationPrompt() {
		// utility class
	}

	/**
	 * Returns the shared deployment root, prompting for it once if unknown and the session
	 * can prompt. Empty when it stays unknown (declined, headless, or suppressed).
	 *
	 * @param reason short description of what needs it, shown in the dialog
	 */
	public static Optional<Path> ensureDeployRoot(String reason) {
		Optional<Path> known = ConfigResolver.deployRoot();
		if (known.isPresent())
			return known;

		if (!canPrompt()) {
			logCannotPrompt(ConfigResolver.DEPLOY_ROOT_KEY);
			return Optional.empty();
		}
		return promptAndPersist(ConfigResolver.DEPLOY_ROOT_KEY, "Locate the shared deployment folder (_deploy)",
				sharedRootMessage(reason));
	}

	/**
	 * Returns the directory recorded under {@code pointerKey}, resolving it in order:
	 * the pointer store; then migration from a legacy per-app location file; then, if the
	 * session can prompt, a directory chooser whose choice is persisted. Empty when it
	 * stays unknown.
	 *
	 * @param pointerKey   key in {@link ConfigResolver#DEPLOY_POINTER}, e.g. {@code deploy.<app>}
	 * @param dialogTitle  the chooser title
	 * @param message      the self-descriptive explanation shown before the chooser
	 * @param legacyFiles  legacy pointer files (one path per line) to migrate from, or null
	 */
	public static Optional<Path> ensureDirectory(String pointerKey, String dialogTitle, String message,
			List<Path> legacyFiles) {
		Optional<Path> known = ConfigResolver.pointerDirectory(pointerKey);
		if (known.isPresent() && Files.isDirectory(known.get()))
			return known;

		Optional<Path> migrated = migrateLegacy(pointerKey, legacyFiles);
		if (migrated.isPresent())
			return migrated;

		if (!canPrompt()) {
			logCannotPrompt(pointerKey);
			return Optional.empty();
		}
		return promptAndPersist(pointerKey, dialogTitle, message);
	}

	/**
	 * Forces a fresh chooser for {@code pointerKey}, ignoring any stored value, and
	 * persists the choice. For self-healing when the stored directory is wrong. Empty when
	 * cancelled or when the session cannot prompt.
	 */
	public static Optional<Path> reselectDirectory(String pointerKey, String dialogTitle, String message) {
		if (!canPrompt()) {
			logCannotPrompt(pointerKey);
			return Optional.empty();
		}
		return promptAndPersist(pointerKey, dialogTitle, message);
	}

	// -------------------------------------------------------------------------
	// Internals
	// -------------------------------------------------------------------------

	private static boolean canPrompt() {
		if (Boolean.getBoolean(NO_PROMPT_PROPERTY))
			return false;
		return !GraphicsEnvironment.isHeadless();
	}

	private static void logCannotPrompt(String pointerKey) {
		LOG.warning("DeployLocationPrompt: directory for '" + pointerKey + "' unknown and cannot prompt (headless or "
				+ NO_PROMPT_PROPERTY + " set). Add " + pointerKey + "=<path> to " + ConfigResolver.DEPLOY_POINTER + ".");
	}

	/** Reads legacy per-app location files; if exactly one distinct existing directory is named, adopts it. */
	private static Optional<Path> migrateLegacy(String pointerKey, List<Path> legacyFiles) {
		if (legacyFiles == null)
			return Optional.empty();
		for (Path legacyFile : legacyFiles) {
			if (legacyFile == null || !Files.isRegularFile(legacyFile))
				continue;
			try {
				Path single = null;
				int distinct = 0;
				for (String line : FileTools.readLines(legacyFile.toString())) {
					String trimmed = line.trim();
					if (trimmed.isEmpty())
						continue;
					Path candidate = Paths.get(trimmed);
					if (Files.isDirectory(candidate) && (single == null || !single.equals(candidate))) {
						if (single == null)
							single = candidate;
						distinct++;
					}
				}
				if (distinct == 1) {
					ConfigResolver.persistPointerDirectory(pointerKey, single);
					LOG.info("DeployLocationPrompt: migrated '" + pointerKey + "' from legacy " + legacyFile + " -> "
							+ single);
					return Optional.of(single);
				}
			} catch (IOException e) {
				LOG.log(Level.WARNING, "DeployLocationPrompt: could not read legacy pointer " + legacyFile, e);
			}
		}
		return Optional.empty();
	}

	private static Optional<Path> promptAndPersist(String pointerKey, String dialogTitle, String message) {
		Path[] chosen = new Path[1];
		try {
			runOnEventThread(() -> chosen[0] = ask(dialogTitle, message));
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Optional.empty();
		} catch (InvocationTargetException e) {
			LOG.log(Level.WARNING, "DeployLocationPrompt: dialog failed", e);
			return Optional.empty();
		}

		if (chosen[0] == null)
			return Optional.empty();
		try {
			ConfigResolver.persistPointerDirectory(pointerKey, chosen[0]);
		} catch (IOException e) {
			LOG.log(Level.WARNING,
					"DeployLocationPrompt: could not remember '" + pointerKey + "' in " + ConfigResolver.DEPLOY_POINTER,
					e);
		}
		return Optional.of(chosen[0]);
	}

	/** Shows the explanation and a folder chooser; returns the chosen directory or null. */
	private static Path ask(String dialogTitle, String message) {
		int proceed = JOptionPane.showConfirmDialog(null, message, dialogTitle, JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.INFORMATION_MESSAGE);
		if (proceed != JOptionPane.OK_OPTION)
			return null;

		JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle(dialogTitle);
		chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION)
			return null;
		return chooser.getSelectedFile().toPath();
	}

	private static String sharedRootMessage(String reason) {
		String why = reason == null || reason.isBlank() ? "An application" : reason;
		return why + " needs its credentials/configuration, which live in your shared deployment\n"
				+ "folder (the cloud-synced \"_deploy\" folder). That folder was not found on this machine.\n\n"
				+ "On the next screen, select the \"_deploy\" root folder -- the one that contains a \"config\"\n"
				+ "subfolder with the .properties files (for example a path like\n"
				+ "    D:\\<Cloud>\\...\\_deploy ).\n\n"
				+ "Your choice is remembered on THIS machine only, in\n"
				+ "    " + ConfigResolver.DEPLOY_POINTER + "\n"
				+ "so you will not be asked again here. On another machine you will be asked once more, because\n"
				+ "the cloud folder may be mounted under a different drive or path there.\n\n"
				+ "(To avoid this dialog in automated/scheduled runs, pre-write that pointer file with a line\n"
				+ ConfigResolver.DEPLOY_ROOT_KEY + "=<path>.)";
	}

	private static void runOnEventThread(Runnable runnable) throws InterruptedException, InvocationTargetException {
		if (SwingUtilities.isEventDispatchThread())
			runnable.run();
		else
			SwingUtilities.invokeAndWait(runnable);
	}
}
