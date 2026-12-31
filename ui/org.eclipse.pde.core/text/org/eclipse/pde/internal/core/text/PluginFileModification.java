/*******************************************************************************
 *  Copyright (c) 2005, 2010 IBM Corporation and others.
 *
 *  This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  which accompanies this distribution, and is available at
 *  https://www.eclipse.org/legal/epl-2.0/
 *
 *  SPDX-License-Identifier: EPL-2.0
 *
 *  Contributors:
 *     IBM Corporation - initial API and implementation
 *******************************************************************************/
package org.eclipse.pde.internal.core.text;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.Assert;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.pde.core.IBaseModel;
import org.eclipse.pde.internal.core.ICoreConstants;
import org.eclipse.pde.internal.core.project.PDEProject;

/**
 * A change to the manifest, plugin.xml, fragment.xml or build.properties of a
 * plug-in, to be applied with {@link PluginFileModifications}.
 */
public final class PluginFileModification {

	/**
	 * Changes the model of the modified file.
	 */
	@FunctionalInterface
	public interface IModelChange {
		void applyTo(IBaseModel model, IProgressMonitor monitor) throws CoreException;
	}

	private final IModelChange fChange;
	private IFile fModelFile;
	private IFile fManifestFile;
	private IFile fXMLFile;
	private IFile fPropertiesFile;
	private boolean fIsBundleModel;

	/**
	 * Create a single model modification - used for modifying single AbstractEditingModels
	 * @param modelFile the basic underlying file for the model you wish to modify.
	 */
	public PluginFileModification(IFile modelFile, IModelChange change) {
		fChange = change;
		singleFileModification(modelFile);
	}

	/**
	 * Create a full IBundlePluginModelBase modification
	 *
	 * @param bundleFile
	 *            the MANIFEST.MF file (must not be {@code null})
	 * @param xmlFile
	 *            the plugin.xml/fragment.xml file for this modification
	 *            (optional - may be {@code null})
	 */
	public PluginFileModification(IFile bundleFile, IFile xmlFile, IModelChange change) {
		fChange = change;
		createFullBundleModification(bundleFile, xmlFile);
	}

	/**
	 * Create a PluginFileModification based on the contents of the project
	 * ie. if the project contains a MANIFEST.MF this will be tagged as a
	 * fullBundleModification, otherwise (this project is an old-style plugin)
	 * this will be a PluginModel/FragmentModel modification.
	 */
	public PluginFileModification(IProject project, IModelChange change) {
		fChange = change;
		IFile xml = PDEProject.getPluginXml(project);
		if (!xml.exists()) {
			xml = PDEProject.getFragmentXml(project);
		}
		if (!xml.exists()) {
			xml = null;
		}
		IFile manifest = PDEProject.getManifest(project);
		if (!manifest.exists() && xml != null) {
			singleFileModification(xml);
		} else if (manifest.exists()) {
			createFullBundleModification(manifest, xml);
		}
	}

	private void singleFileModification(IFile file) {
		assignFile(file);
		if (fManifestFile != null) {
			fModelFile = fManifestFile;
		} else if (fXMLFile != null) {
			fModelFile = fXMLFile;
		} else if (fPropertiesFile != null) {
			fModelFile = fPropertiesFile;
		}
		fIsBundleModel = file.getName().equals(ICoreConstants.MANIFEST_FILENAME);
	}

	private void createFullBundleModification(IFile bundleFile, IFile xmlFile) {
		assignFile(bundleFile);
		assignFile(xmlFile);

		Assert.isNotNull(fManifestFile);
		fModelFile = fManifestFile;
		fIsBundleModel = true;
	}

	private void assignFile(IFile file) {
		if (file == null) {
			return;
		}
		String name = file.getName();
		if (name.equals(ICoreConstants.MANIFEST_FILENAME)) {
			fManifestFile = file;
		} else if (name.equals(ICoreConstants.PLUGIN_FILENAME_DESCRIPTOR) || name.equals(ICoreConstants.FRAGMENT_FILENAME_DESCRIPTOR)) {
			fXMLFile = file;
		} else if (name.endsWith(PluginFileModifications.F_PROPERTIES)) {
			fPropertiesFile = file;
		}
	}

	public void applyTo(IBaseModel model, IProgressMonitor monitor) throws CoreException {
		fChange.applyTo(model, monitor);
	}

	public IFile getFile() {
		return fModelFile;
	}

	public IFile getManifestFile() {
		return fManifestFile;
	}

	public IFile getXMLFile() {
		return fXMLFile;
	}

	public IFile getPropertiesFile() {
		return fPropertiesFile;
	}

	public boolean isFullBundleModification() {
		return fIsBundleModel;
	}
}
