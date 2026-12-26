package com.cezarykluczynski.stapi.etl.common.service.step.fix.workspace

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.GitCommandRunner
import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path

class FixWorkspaceTest extends Specification {

	static final String FILE = 'etl/src/A.java'

	@TempDir
	Path directory

	GitCommandRunner gitCommandRunner = new GitCommandRunner()
	FixPathValidator fixPathValidatorMock = Mock()
	Path repository
	Path workspace
	FixWorkspace fixWorkspace

	void setup() {
		repository = Files.createDirectories(directory.resolve('repository'))
		workspace = directory.resolve('workspace')
		Files.createDirectories(repository.resolve('etl/src'))
		Files.writeString(repository.resolve(FILE), 'one\n\ttwo\nthree\nthree\n')
		git('init', '--quiet')
		git('add', '.')
		git('-c', 'user.name=Test', '-c', 'user.email=test@example.com', '-c', 'commit.gpgsign=false', 'commit', '--quiet', '-m', 'First')
		fixWorkspace = new FixWorkspace(new StepFixProperties(repository: repository.toString()),
				new StepCheckProperties(repositoryDirectory: workspace.toString()), fixPathValidatorMock, gitCommandRunner)
	}

	void "changes a clone, and makes a patch from the changes"() {
		when:
		String commit = fixWorkspace.create()

		then:
		0 * _
		commit ==~ /[0-9a-f]{40}/
		fixWorkspace.directory == workspace
		fixWorkspace.changedFiles.empty

		when:
		fixWorkspace.edit(FILE, '\ttwo\n', '\t$2 and \\2\n')
		fixWorkspace.write('etl/src/test/B.groovy', 'first')
		fixWorkspace.write('etl/src/test/B.groovy', 'second\n')

		then:
		1 * fixPathValidatorMock.validate(FILE)
		2 * fixPathValidatorMock.validate('etl/src/test/B.groovy')
		0 * _
		fixWorkspace.changedFiles == [FILE, 'etl/src/test/B.groovy']
		Files.readString(workspace.resolve(FILE)) == 'one\n\t$2 and \\2\nthree\nthree\n'
		Files.readString(repository.resolve(FILE)).contains('two')

		when: 'the patch is applied where it came from'
		Path patch = directory.resolve('fix.patch')
		Files.writeString(patch, fixWorkspace.createPatch())
		git('apply', patch.toString())

		then:
		Files.readString(repository.resolve('etl/src/test/B.groovy')).normalize() == 'second\n'
	}

	void "refuses changes that are not clear or not allowed"() {
		given:
		fixWorkspace.create()

		when:
		change(fixWorkspace)

		then:
		IllegalArgumentException e = thrown()
		e.message.contains(message)
		fixWorkspace.changedFiles.empty

		where:
		change                                        | message
		({ it.edit(FILE, 'three', 'four') })          | 'is 2 times'
		({ it.edit(FILE, 'five', 'four') })           | 'is 0 times'
		({ it.edit('etl/src/C.java', 'five', '') })   | 'no file'
		({ it.write(FILE, 'four') })                  | 'can only be edited'
	}

	void "changes nothing when the path is refused"() {
		given:
		fixWorkspace.create()

		when:
		fixWorkspace.write('a.sh', 'x')

		then:
		1 * fixPathValidatorMock.validate('a.sh') >> { throw new IllegalArgumentException('No') }
		0 * _
		thrown(IllegalArgumentException)
		!Files.exists(workspace.resolve('a.sh'))
	}

	private void git(String... arguments) {
		gitCommandRunner.run(repository, 0, arguments.toList())
	}

}
