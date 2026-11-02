package com.github.TKnudsen.ComplexDataObject.model.io;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

import com.github.TKnudsen.ComplexDataObject.model.io.config.ConfigResolver;
import com.github.TKnudsen.ComplexDataObject.model.io.config.DeployLocationPrompt;

/**
 * Resolves the machine-specific deploy directory used as the root for a project's file
 * access operations.
 *
 * <p>
 * The deploy directory is a single folder on each machine that holds a project's data,
 * configuration, and credential files. It lives outside any git project folder, so its
 * contents are never accidentally committed and different machines can point to different
 * locations.
 *
 * <h2>Per-project deployment folders</h2>
 * <p>
 * Each project that needs its own independent deploy directory subclasses this class,
 * passes a project-specific deploy location file name to the constructor, and exposes
 * static convenience methods that delegate to a private singleton instance. The instance
 * methods here are prefixed with {@code resolve} to avoid the Java restriction that
 * prohibits static methods in subclasses from hiding instance methods of the same
 * signature in the superclass.
 *
 * <h2>How the directory is determined</h2>
 * <p>
 * The location is resolved and remembered through the shared {@link ConfigResolver}
 * pointer store ({@link ConfigResolver#DEPLOY_POINTER}), under the key
 * {@code deploy.<project>} derived from the constructor's file name. On first access, if
 * the pointer has no entry, a legacy per-app location file (the constructor's name, in the
 * working directory) is migrated if it names a single existing directory; otherwise a
 * self-descriptive directory chooser is shown (interactive sessions only -- see
 * {@link DeployLocationPrompt}) and the confirmed selection is persisted. This is the same
 * mechanism the shared deployment root uses, so there is one pointer file and one chooser
 * across the stack.
 *
 * @version 3.0 unified onto ConfigResolver in November 2026
 */
public class GlobalFileFolder {

	private static final Logger LOG = Logger.getLogger(GlobalFileFolder.class.getName());

	private final String deployLocationFile;
	private final String pointerKey;
	private final String project;
	private String globalResourcesDir = null;

	/**
	 * Creates a new instance backed by the given legacy deploy location file name, from
	 * which the project name and pointer key {@code deploy.<project>} are derived.
	 *
	 * @param deployLocationFile legacy per-app location file name (e.g.
	 *                           {@code deploy_locations_<app>.txt}); must not be null/blank
	 */
	public GlobalFileFolder(String deployLocationFile) {
		if (deployLocationFile == null || deployLocationFile.trim().isEmpty())
			throw new IllegalArgumentException("GlobalFileFolder: deployLocationFile must not be null or blank");
		this.deployLocationFile = deployLocationFile;
		this.project = project(deployLocationFile);
		this.pointerKey = "deploy." + project;
	}

	/** Derives the project name from a legacy file name, e.g. deploy_locations_<app>.txt -> <app>. */
	private static String project(String deployLocationFile) {
		String base = deployLocationFile.trim();
		int dot = base.lastIndexOf('.');
		if (dot > 0)
			base = base.substring(0, dot);
		String prefix = "deploy_locations_";
		if (base.startsWith(prefix))
			base = base.substring(prefix.length());
		base = base.trim();
		return base.isEmpty() ? "app" : base;
	}

	// -------------------------------------------------------------------------
	// Instance API - prefixed with "resolve" (see class Javadoc).
	// -------------------------------------------------------------------------

	/**
	 * Returns the machine-specific deploy directory, resolving it on first call.
	 *
	 * @return the absolute path to the deploy directory; never null
	 * @throws IllegalStateException if the directory cannot be determined
	 */
	public String resolveGlobalResourcesDir() {
		if (globalResourcesDir != null)
			return globalResourcesDir;

		Optional<Path> resolved = DeployLocationPrompt.ensureDirectory(pointerKey,
				"Choose the " + project + " data folder", chooserMessage(),
				List.of(Paths.get(deployLocationFile)));
		if (resolved.isPresent()) {
			globalResourcesDir = resolved.get().toString();
			return globalResourcesDir;
		}

		throw new IllegalStateException("GlobalFileFolder.resolveGlobalResourcesDir: unable to identify the deploy"
				+ " folder for '" + project + "'. Add " + pointerKey + "=<path> to " + ConfigResolver.DEPLOY_POINTER
				+ ", or run interactively to select it.");
	}

	/**
	 * Forces a fresh directory-chooser prompt and re-resolves the deploy directory from
	 * scratch, regardless of any stored value. For callers that resolved a directory that
	 * turned out to be wrong and want to self-heal. The confirmed selection is persisted.
	 *
	 * @return the freshly selected deploy directory, or {@code null} if cancelled/headless
	 */
	public String resolveReselectedGlobalResourcesDir() {
		globalResourcesDir = null;
		Optional<Path> reselected = DeployLocationPrompt.reselectDirectory(pointerKey,
				"Choose the " + project + " data folder", chooserMessage());
		globalResourcesDir = reselected.map(Path::toString).orElse(null);
		return globalResourcesDir;
	}

	public InputStream resolveResourceAsStream(String resourceName) throws IOException {
		return new FileInputStream(resolveResourceFile(resourceName));
	}

	public URL resolveResource(String resourceName) throws IOException {
		File file = resolveResourceFile(resourceName);
		if (!file.exists())
			throw new FileNotFoundException(
					"GlobalFileFolder.resolveResource: resource not found: " + file.getAbsolutePath());
		return file.toURI().toURL();
	}

	public File resolveFile(String fileName) throws IOException {
		return resolveResourceFile(fileName);
	}

	public String resolveFileName(String fileName) {
		return resolveGlobalResourcesDir() + File.separator + fileName;
	}

	// -------------------------------------------------------------------------
	// Private helpers
	// -------------------------------------------------------------------------

	private String chooserMessage() {
		return "The " + project + " application needs its data folder, which holds its data, settings and\n"
				+ "credential files and lives outside any git project. It was not found on this machine.\n\n"
				+ "On the next screen, select the " + project + " deploy/data folder.\n\n"
				+ "Your choice is remembered on THIS machine only, in\n    " + ConfigResolver.DEPLOY_POINTER + "\n"
				+ "(key " + pointerKey + "), so you will not be asked again here.";
	}

	private File resolveResourceFile(String fileName) throws IOException {
		LOG.fine("GlobalFileFolder: resolving '" + fileName + "' under the " + project + " deploy folder");
		return new File(resolveGlobalResourcesDir(), fileName);
	}
}
