/*******************************************************************************
 *  Copyright (c) 2026 Vector Informatik GmbH and others.
 *
 *  This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  which accompanies this distribution, and is available at
 *  https://www.eclipse.org/legal/epl-2.0/
 *
 *  SPDX-License-Identifier: EPL-2.0
 *
 *  Contributors:
 *     Vector Informatik GmbH - initial API and implementation
 *******************************************************************************/
package org.eclipse.pde.ui.tests.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.jface.text.IDocument;
import org.eclipse.pde.core.IBaseModel;
import org.eclipse.pde.core.build.IBuildEntry;
import org.eclipse.pde.core.build.IBuildModel;
import org.eclipse.pde.internal.core.ibundle.IBundle;
import org.eclipse.pde.internal.core.ibundle.IBundlePluginModelBase;
import org.eclipse.pde.internal.core.text.PluginFileModification;
import org.eclipse.pde.internal.core.text.PluginFileModifications;
import org.eclipse.pde.internal.ui.IPDEUIConstants;
import org.eclipse.pde.internal.ui.editor.plugin.ManifestEditor;
import org.eclipse.pde.internal.ui.util.ModelModification;
import org.eclipse.pde.internal.ui.util.PDEModelUtility;
import org.eclipse.pde.ui.tests.util.ProjectUtils;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;
import org.eclipse.ui.part.FileEditorInput;
import org.eclipse.ui.texteditor.ITextEditor;
import org.junit.After;
import org.junit.Before;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.osgi.framework.Constants;

public class PluginFileModificationsTest {

	@ClassRule
	public static final TestRule CLEAR_WORKSPACE = ProjectUtils.DELETE_ALL_WORKSPACE_PROJECTS_BEFORE_AND_AFTER;

	@Rule
	public final TestRule deleteCreatedProjects = ProjectUtils.DELETE_CREATED_WORKSPACE_PROJECTS_AFTER;

	private static final String TEXT_EDITOR_ID = "org.eclipse.ui.DefaultTextEditor";

	private static final String MANIFEST = """
			Manifest-Version: 1.0
			Bundle-ManifestVersion: 2
			Bundle-SymbolicName: modification.test
			Bundle-Version: 1.0.0
			X-Custom:   keeps its   spacing
			""";

	private static final String BUILD_PROPERTIES = """
			# keeps this comment
			bin.includes = META-INF/
			""";

	private final IWorkbenchPage page = PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage();

	private IProject project;
	private IFile manifest;
	private IFile buildProperties;

	@Before
	public void createProject() throws CoreException {
		project = ProjectUtils.createPluginProject("modification.test", "1.0.0");
		project.getFolder("META-INF").delete(true, null);
		project.getFile("build.properties").delete(true, null);
		manifest = ProjectUtils.createFile(project, IPath.fromOSString("META-INF/MANIFEST.MF"), MANIFEST);
		buildProperties = ProjectUtils.createFile(project, IPath.fromOSString("build.properties"), BUILD_PROPERTIES);
	}

	@After
	public void closeEditors() {
		page.closeAllEditors(false);
	}

	@Test
	public void testWithoutEditorChangesManifestFile() throws Exception {
		PluginFileModifications.apply(setBundleName("Renamed"), new NullProgressMonitor());

		assertEquals(normalize(MANIFEST) + "Bundle-Name: Renamed\n", normalize(manifest.readString()));
	}

	@Test
	public void testWithoutEditorChangesBuildProperties() throws Exception {
		PluginFileModifications.apply(addToBinIncludes("OSGI-INF/"), new NullProgressMonitor());

		String content = normalize(buildProperties.readString());
		assertTrue(content, content.startsWith("# keeps this comment\n"));
		assertTrue(content, content.contains("OSGI-INF/"));
	}

	@Test
	public void testOpenManifestEditorKeepsUnsavedChanges() throws Exception {
		ManifestEditor editor = openManifestEditor();
		IBundle bundle = ((IBundlePluginModelBase) editor.getAggregateModel()).getBundleModel().getBundle();
		bundle.setHeader(Constants.BUNDLE_VENDOR, "Unsaved");
		assertTrue(editor.isDirty());

		PluginFileModifications.apply(setBundleName("Renamed"), new NullProgressMonitor());

		assertEquals("Renamed", bundle.getHeader(Constants.BUNDLE_NAME));
		assertFalse("The editor must be saved with the modification", editor.isDirty());
		String content = manifest.readString();
		assertTrue(content, content.contains("Bundle-Name: Renamed"));
		assertTrue(content, content.contains("Bundle-Vendor: Unsaved"));
	}

	@Test
	public void testModelModificationCanLeaveEditorUnsaved() throws Exception {
		ManifestEditor editor = openManifestEditor();

		PDEModelUtility.modifyModel(new ModelModification(project) {
			@Override
			protected void modifyModel(IBaseModel model, IProgressMonitor monitor) {
				setHeader(model, "Renamed");
			}

			@Override
			public boolean saveOpenEditor() {
				return false;
			}
		}, new NullProgressMonitor());

		IBundle bundle = ((IBundlePluginModelBase) editor.getAggregateModel()).getBundleModel().getBundle();
		assertEquals("Renamed", bundle.getHeader(Constants.BUNDLE_NAME));
		assertTrue(editor.isDirty());
		assertEquals(normalize(MANIFEST), normalize(manifest.readString()));
	}

	@Test
	public void testModificationFromBackgroundThreadUsesOpenManifestEditor() throws Exception {
		ManifestEditor editor = openManifestEditor();

		applyInBackground(setBundleName("Renamed"));

		IBundle bundle = ((IBundlePluginModelBase) editor.getAggregateModel()).getBundleModel().getBundle();
		assertEquals("Renamed", bundle.getHeader(Constants.BUNDLE_NAME));
		assertTrue(manifest.readString().contains("Bundle-Name: Renamed"));
	}

	@Test
	public void testOpenTextEditorIsChangedInUIThread() throws Exception {
		ITextEditor editor = (ITextEditor) IDE.openEditor(page, new FileEditorInput(manifest), TEXT_EDITOR_ID);
		IDocument document = editor.getDocumentProvider().getDocument(editor.getEditorInput());
		Thread[] modifyingThread = new Thread[1];

		applyInBackground(new PluginFileModification(manifest, (model, monitor) -> {
			modifyingThread[0] = Thread.currentThread();
			setHeader(model, "Renamed");
		}));
		processEventsUntil(() -> document.get().contains("Bundle-Name: Renamed"));

		assertEquals(Display.getDefault().getThread(), modifyingThread[0]);
		assertTrue(manifest.readString().contains("Bundle-Name: Renamed"));
		assertFalse(editor.isDirty());
	}

	private static void applyInBackground(PluginFileModification modification) {
		Thread thread = new Thread(() -> PluginFileModifications.apply(modification, new NullProgressMonitor()));
		thread.start();
		processEventsUntil(() -> !thread.isAlive());
	}

	private ManifestEditor openManifestEditor() throws CoreException {
		project.refreshLocal(IResource.DEPTH_INFINITE, null);
		return (ManifestEditor) IDE.openEditor(page, new FileEditorInput(manifest),
				IPDEUIConstants.MANIFEST_EDITOR_ID);
	}

	private PluginFileModification setBundleName(String name) {
		return new PluginFileModification(project, (model, monitor) -> setHeader(model, name));
	}

	private static void setHeader(IBaseModel model, String name) {
		((IBundlePluginModelBase) model).getBundleModel().getBundle().setHeader(Constants.BUNDLE_NAME, name);
	}

	private PluginFileModification addToBinIncludes(String token) {
		return new PluginFileModification(buildProperties, (model, monitor) -> ((IBuildModel) model).getBuild()
				.getEntry(IBuildEntry.BIN_INCLUDES).addToken(token));
	}

	private static void processEventsUntil(BooleanSupplier condition) {
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
		Display display = Display.getCurrent();
		while (!condition.getAsBoolean() && System.nanoTime() < end) {
			if (!display.readAndDispatch()) {
				Thread.onSpinWait();
			}
		}
		assertTrue("Timed out", condition.getAsBoolean());
	}

	private static String normalize(String content) {
		return content.replace("\r\n", "\n");
	}
}
