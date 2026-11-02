package com.github.TKnudsen.ComplexDataObject.model.io.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

/**
 * Locates credential and configuration files through one shared, ordered
 * search, so the various domain loaders (database, external APIs, outbound
 * email) stop each inventing their own lookup. The first existing candidate
 * wins:
 *
 * <ol>
 * <li>an explicit file path from a system property (e.g.
 * {@code -Dstratoapi.credentials.file=...}), when the caller names one;</li>
 * <li>{@code config/<fileName>} relative to the working directory -- the
 * execution context: the project root in the IDE, the deployment folder when
 * run from there;</li>
 * <li>{@code <fileName>} in the working directory root -- a legacy location
 * kept so existing layouts keep resolving;</li>
 * <li>{@code <deploy root>/config/<fileName>} -- the shared, app-neutral
 * deployment store (a cloud-synced folder), used for capability-scoped
 * credentials such as an API license shared by every application;</li>
 * <li>{@code ~/.tknudsen/<fileName>} -- a personal per-machine fallback;</li>
 * <li>any caller-supplied legacy fallbacks, appended last for backward
 * compatibility.</li>
 * </ol>
 *
 * <p>
 * The shared deployment store sits below the working directory on purpose: a
 * machine-global pointer must never outrank the context, or a development run
 * would silently load deployed credentials. Capability-scoped files, placed
 * only in the shared store and in no repository, still fall through to it in
 * every context.
 * </p>
 *
 * <p>
 * This class only locates and reads files; it does not interpret their contents
 * and holds no domain knowledge.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public final class ConfigResolver {

	/**
	 * The configuration sub-folder searched under the working directory and the
	 * deployment root.
	 */
	public static final String CONFIG_SUBFOLDER = "config";

	/** The personal per-machine fallback folder, {@code ~/.tknudsen}. */
	public static final Path PERSONAL_HOME = Paths.get(System.getProperty("user.home"), ".tknudsen");

	/**
	 * Local, per-machine pointer recording where deployment folders are mounted on
	 * this machine (a cloud-synced folder may live under a different drive per
	 * machine). It is the single store for both the shared root
	 * ({@value #DEPLOY_ROOT_KEY}) and each app's own deploy directory
	 * ({@code deploy.<app>}). It holds paths, not secrets.
	 */
	public static final Path DEPLOY_POINTER = PERSONAL_HOME.resolve("deploy-location.properties");

	/**
	 * Key in {@link #DEPLOY_POINTER} holding the shared, app-neutral deployment
	 * root path.
	 */
	public static final String DEPLOY_ROOT_KEY = "deploy.root";

	private ConfigResolver() {
		// utility class
	}

	/**
	 * A directory recorded under {@code key} in the per-machine
	 * {@link #DEPLOY_POINTER}, or empty when the key is absent or the pointer
	 * cannot be read.
	 */
	public static Optional<Path> pointerDirectory(String key) {
		if (key == null || key.isBlank())
			return Optional.empty();
		if (Files.isRegularFile(DEPLOY_POINTER))
			try (InputStream in = Files.newInputStream(DEPLOY_POINTER)) {
				Properties pointer = new Properties();
				pointer.load(in);
				String value = pointer.getProperty(key);
				if (value != null && !value.isBlank())
					return Optional.of(Paths.get(value.strip()));
			} catch (IOException ignored) {
				// A corrupt or unreadable pointer is treated as absent.
			}
		return Optional.empty();
	}

	/**
	 * Records {@code directory} under {@code key} in the per-machine
	 * {@link #DEPLOY_POINTER}, merging with any existing keys, so it is found
	 * without prompting on subsequent runs.
	 */
	public static void persistPointerDirectory(String key, Path directory) throws IOException {
		Objects.requireNonNull(key, "key");
		Objects.requireNonNull(directory, "directory");
		Files.createDirectories(PERSONAL_HOME);
		Properties pointer = new Properties();
		if (Files.isRegularFile(DEPLOY_POINTER))
			try (InputStream in = Files.newInputStream(DEPLOY_POINTER)) {
				pointer.load(in);
			}
		pointer.setProperty(key, directory.toAbsolutePath().normalize().toString());
		try (OutputStream out = Files.newOutputStream(DEPLOY_POINTER)) {
			pointer.store(out, "Per-machine pointers to deployment folders. Paths, not secrets.");
		}
	}

	/**
	 * The shared deployment root on this machine, from the
	 * {@value #DEPLOY_ROOT_KEY} key of the local {@link #DEPLOY_POINTER}. Empty when
	 * it is not recorded yet.
	 */
	public static Optional<Path> deployRoot() {
		return pointerDirectory(DEPLOY_ROOT_KEY);
	}

	/** Persists the shared deployment root under {@value #DEPLOY_ROOT_KEY}. */
	public static void persistDeployRoot(Path root) throws IOException {
		persistPointerDirectory(DEPLOY_ROOT_KEY, root);
	}

	/**
	 * The ordered candidate paths for {@code fileName} (see the class
	 * documentation), whether or not they exist. Useful for diagnostics.
	 *
	 * @param fileName               the bare file name, e.g.
	 *                               {@code email-credentials.properties}
	 * @param overrideSystemProperty the system property naming an explicit file
	 *                               path, or null
	 * @param legacyFallbacks        extra paths appended last, or null
	 */
	public static List<Path> candidates(String fileName, String overrideSystemProperty, String overrideEnvironment,
			List<Path> legacyFallbacks) {
		if (fileName == null || fileName.isBlank())
			throw new IllegalArgumentException("fileName must not be null or blank");

		List<Path> candidates = new ArrayList<>();

		String override = overrideSystemProperty == null ? null : System.getProperty(overrideSystemProperty);
		if ((override == null || override.isBlank()) && overrideEnvironment != null)
			override = System.getenv(overrideEnvironment);
		if (override != null && !override.isBlank())
			candidates.add(Paths.get(override.strip()));

		candidates.add(Paths.get(CONFIG_SUBFOLDER, fileName).toAbsolutePath().normalize());
		candidates.add(Paths.get(fileName).toAbsolutePath().normalize());

		Optional<Path> deploy = deployRoot();
		if (deploy.isPresent())
			candidates.add(deploy.get().resolve(CONFIG_SUBFOLDER).resolve(fileName).normalize());

		candidates.add(PERSONAL_HOME.resolve(fileName).normalize());

		if (legacyFallbacks != null)
			for (Path fallback : legacyFallbacks)
				if (fallback != null)
					candidates.add(fallback.normalize());

		return candidates;
	}

	/**
	 * The first existing candidate path for {@code fileName}, or empty when none
	 * exists.
	 */
	public static Optional<Path> resolve(String fileName, String overrideSystemProperty, String overrideEnvironment,
			List<Path> legacyFallbacks) {
		for (Path candidate : candidates(fileName, overrideSystemProperty, overrideEnvironment, legacyFallbacks))
			if (Files.isRegularFile(candidate))
				return Optional.of(candidate);
		return Optional.empty();
	}

	/** Convenience: resolve with no override and no legacy fallbacks. */
	public static Optional<Path> resolve(String fileName) {
		return resolve(fileName, null, null, null);
	}

	/**
	 * Loads the first existing candidate for {@code fileName} as
	 * {@link Properties}, or returns empty {@link Properties} when none exists. The
	 * chosen path, when any, is reported via {@code loadedFrom}.
	 *
	 * @param fileName               the bare file name
	 * @param overrideSystemProperty the system property naming an explicit file
	 *                               path, or null
	 * @param legacyFallbacks        extra paths appended last, or null
	 * @param loadedFrom             single-element holder set to the loaded path,
	 *                               or null if unwanted
	 * @throws IOException if a located file cannot be read
	 */
	public static Properties load(String fileName, String overrideSystemProperty, String overrideEnvironment,
			List<Path> legacyFallbacks, Path[] loadedFrom) throws IOException {
		Properties properties = new Properties();
		Optional<Path> path = resolve(fileName, overrideSystemProperty, overrideEnvironment, legacyFallbacks);
		if (path.isPresent()) {
			try (InputStream in = Files.newInputStream(path.get())) {
				properties.load(in);
			}
			if (loadedFrom != null && loadedFrom.length > 0)
				loadedFrom[0] = path.get();
		}
		return properties;
	}

	/** Convenience: load with no override and no legacy fallbacks. */
	public static Properties load(String fileName) throws IOException {
		return load(fileName, null, null, null, null);
	}

	/**
	 * Like {@link #resolve(String, String, String, List)}, but when the file is not
	 * found and the deployment root is still unknown, prompts for the root once
	 * (interactive sessions only; see {@link DeployLocationPrompt}), persists it,
	 * and retries. In headless or batch contexts it behaves exactly like
	 * {@link #resolve}.
	 *
	 * @param reason short, human-readable description of what needs the file, shown
	 *               in the prompt
	 */
	public static Optional<Path> resolveInteractively(String fileName, String overrideSystemProperty,
			String overrideEnvironment, List<Path> legacyFallbacks, String reason) {
		Optional<Path> found = resolve(fileName, overrideSystemProperty, overrideEnvironment, legacyFallbacks);
		if (found.isPresent())
			return found;
		if (DeployLocationPrompt.ensureDeployRoot(reason).isPresent())
			return resolve(fileName, overrideSystemProperty, overrideEnvironment, legacyFallbacks);
		return Optional.empty();
	}

	/**
	 * Interactive counterpart of
	 * {@link #load(String, String, String, List, Path[])}.
	 */
	public static Properties loadInteractively(String fileName, String overrideSystemProperty,
			String overrideEnvironment, List<Path> legacyFallbacks, Path[] loadedFrom, String reason)
			throws IOException {
		resolveInteractively(fileName, overrideSystemProperty, overrideEnvironment, legacyFallbacks, reason);
		return load(fileName, overrideSystemProperty, overrideEnvironment, legacyFallbacks, loadedFrom);
	}

	/**
	 * A human-readable, newline-separated listing of the candidate paths, for error
	 * messages.
	 */
	public static String describeCandidates(String fileName, String overrideSystemProperty, String overrideEnvironment,
			List<Path> legacyFallbacks) {
		StringBuilder builder = new StringBuilder();
		int index = 1;
		for (Path candidate : candidates(fileName, overrideSystemProperty, overrideEnvironment, legacyFallbacks))
			builder.append("  ").append(index++).append(". ").append(candidate).append('\n');
		return builder.toString();
	}
}
