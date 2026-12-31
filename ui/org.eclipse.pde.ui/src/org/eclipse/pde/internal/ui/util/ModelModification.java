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
package org.eclipse.pde.internal.ui.util;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.pde.core.IBaseModel;
import org.eclipse.pde.internal.core.text.PluginFileModification;

/**
 * ModelModification class used by the PDEModelUtility
 * Subclass me to create changes to your models.
 * <p>
 * Code that needs no UI uses {@link PluginFileModification} instead. This class
 * is also used by projects outside PDE.
 */
public abstract class ModelModification {

	private final PluginFileModification fModification;

	/**
	 * Create a single model modification - used for modifying single AbstractEditingModels
	 * @param modelFile the basic underlying file for the model you wish to modify.
	 */
	public ModelModification(IFile modelFile) {
		fModification = new PluginFileModification(modelFile, this::modifyModel);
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
	public ModelModification(IFile bundleFile, IFile xmlFile) {
		fModification = new PluginFileModification(bundleFile, xmlFile, this::modifyModel);
	}

	/**
	 * Create a ModelModification based on the contents of the project
	 * ie. if the project contains a MANIFEST.MF this will be tagged as a
	 * fullBundleModification, otherwise (this project is an old-style plugin)
	 * this will be a PluginModel/FragmentModel modification.
	 */
	public ModelModification(IProject project) {
		fModification = new PluginFileModification(project, this::modifyModel);
	}

	PluginFileModification getPluginFileModification() {
		return fModification;
	}

	/**
	 * Invoke this using PDEModelUtility.modifyModel(ModelModification modification)
	 * Clients / subclasses should not invoke this method.
	 */
	protected abstract void modifyModel(IBaseModel model, IProgressMonitor monitor) throws CoreException;

	protected final IFile getFile() {
		return fModification.getFile();
	}

	protected final IFile getManifestFile() {
		return fModification.getManifestFile();
	}

	protected final IFile getXMLFile() {
		return fModification.getXMLFile();
	}

	protected final IFile getPropertiesFile() {
		return fModification.getPropertiesFile();
	}

	protected final boolean isFullBundleModification() {
		return fModification.isFullBundleModification();
	}

	public boolean saveOpenEditor() {
		return true;
	}
}
