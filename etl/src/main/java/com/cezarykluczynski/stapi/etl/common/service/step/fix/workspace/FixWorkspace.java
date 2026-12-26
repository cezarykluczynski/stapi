package com.cezarykluczynski.stapi.etl.common.service.step.fix.workspace;

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.GitCommandRunner;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Clone of the repository in which Claude makes changes. Each change is committed, so tools that read committed files see it. Code of the
 * repository never runs here, because it could change the settings of git, with which this application then runs.
 */
@Service
@RequiredArgsConstructor
public class FixWorkspace {

	private static final String DIFF = "diff";
	private static final String HEAD = "HEAD";
	private static final String QUIET = "--quiet";
	private static final String NAME_ONLY = "--name-only";
	private static final String SETTING = "-c";

	private final StepFixProperties stepFixProperties;
	private final StepCheckProperties stepCheckProperties;
	private final FixPathValidator fixPathValidator;
	private final GitCommandRunner gitCommandRunner;

	private String originalCommit;

	/**
	 * @return commit that is corrected
	 */
	public String create() {
		Path repository = Path.of(stepFixProperties.getRepository());
		String revision = gitCommandRunner.run(repository, 0, List.of("rev-parse", stepFixProperties.getRevision() + "^{commit}")).strip();
		gitCommandRunner.run(repository, 0, List.of("clone", QUIET, "--no-checkout", "--config", "core.autocrlf=false", ".",
				getDirectory().toAbsolutePath().toString()));
		git("checkout", QUIET, "--detach", revision);
		originalCommit = revision;
		return revision;
	}

	public Path getDirectory() {
		return Path.of(stepCheckProperties.getRepositoryDirectory());
	}

	public void edit(String path, String oldText, String newText) {
		fixPathValidator.validate(path);
		Path file = getDirectory().resolve(path);
		if (!Files.exists(file)) {
			throw new IllegalArgumentException(String.format("There is no file %s.", path));
		}
		try {
			String content = Files.readString(file);
			int count = StringUtils.countMatches(content, oldText);
			if (count != 1) {
				throw new IllegalArgumentException(String.format("The old text is %d times in the file, instead of once.", count));
			}
			save(path, StringUtils.replaceOnce(content, oldText, newText));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * Creates a file, or replaces one that was created before in the same way.
	 */
	public void write(String path, String content) {
		fixPathValidator.validate(path);
		if (!git("ls-tree", NAME_ONLY, originalCommit, "--", path).isEmpty()) {
			throw new IllegalArgumentException(String.format("%s exists, so it can only be edited.", path));
		}
		try {
			save(path, content);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	public List<String> getChangedFiles() {
		return git(DIFF, NAME_ONLY, originalCommit, HEAD).lines().toList();
	}

	public String createPatch() {
		return git(DIFF, originalCommit, HEAD);
	}

	private void save(String path, String content) throws IOException {
		Path file = getDirectory().resolve(path);
		Path parent = file.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		Files.writeString(file, content);
		git("add", path);
		git(SETTING, "user.name=STAPI", SETTING, "user.email=stapi@localhost", SETTING, "commit.gpgsign=false", "commit", QUIET, "--allow-empty",
				"--message", "Change " + path);
	}

	private String git(String... arguments) {
		return gitCommandRunner.run(getDirectory(), 0, List.of(arguments));
	}

}
