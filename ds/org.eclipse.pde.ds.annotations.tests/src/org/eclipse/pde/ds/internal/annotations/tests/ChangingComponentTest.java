package org.eclipse.pde.ds.internal.annotations.tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Arrays;
import java.util.jar.Manifest;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.runtime.CoreException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ChangingComponentTest extends CompilationParticipantTest {

	private static final String FIRST_XML = "OSGI-INF/first.xml";
	private static final String SECOND_XML = "OSGI-INF/second.xml";

	private IFile source;
	private String sourceWithoutAnnotation;

	@Override
	protected String getTestProjectName() {
		return "ds.annotations.test3";
	}

	@BeforeEach
	public void readSource() throws CoreException {
		source = testProject.getFile("src/ds/annotations/test3/ChangingComponent.java");
		sourceWithoutAnnotation = source.readString();
	}

	@AfterEach
	public void restoreSource() throws CoreException {
		setSourceAndBuild(sourceWithoutAnnotation);
	}

	@Test
	public void addedAnnotationCreatesComponent() throws Exception {
		assertComponents();

		setComponentName("first");

		assertComponents(FIRST_XML);
		assertThat(testProject.getFile(FIRST_XML).readString()).contains("name=\"first\"",
				"ds.annotations.test3.ChangingComponent", "java.lang.Runnable");
	}

	@Test
	public void changedAnnotationReplacesComponent() throws Exception {
		setComponentName("first");

		setComponentName("second");

		assertComponents(SECOND_XML);
	}

	@Test
	public void removedAnnotationRemovesComponent() throws Exception {
		setComponentName("first");

		setSourceAndBuild(sourceWithoutAnnotation);

		assertComponents();
	}

	private void setComponentName(String name) throws CoreException {
		setSourceAndBuild(sourceWithoutAnnotation.replace("public class",
				"@org.osgi.service.component.annotations.Component(name = \"" + name + "\")\npublic class"));
	}

	private void setSourceAndBuild(String content) throws CoreException {
		source.setContents(content.getBytes(), IResource.FORCE, null);
		testProject.build(IncrementalProjectBuilder.INCREMENTAL_BUILD, null);
	}

	private void assertComponents(String... paths) throws CoreException, IOException {
		for (String path : new String[] { FIRST_XML, SECOND_XML }) {
			boolean expected = Arrays.asList(paths).contains(path);
			assertThat(testProject.getFile(path).exists()).as(path + " exists").isEqualTo(expected);
			assertThat(testProject.getFile("build.properties").readString().contains(path))
					.as(path + " is in build.properties").isEqualTo(expected);
		}
		Manifest manifest = new Manifest(testProject.getFile("META-INF/MANIFEST.MF").getContents());
		String expectedHeader = paths.length == 0 ? null : String.join(",", paths);
		assertThat(manifest.getMainAttributes().getValue("Service-Component")).isEqualTo(expectedHeader);
	}
}
