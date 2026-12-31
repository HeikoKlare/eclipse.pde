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

import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.filebuffers.FileBuffers;
import org.eclipse.core.filebuffers.ITextFileBuffer;
import org.eclipse.core.filebuffers.ITextFileBufferManager;
import org.eclipse.core.filebuffers.LocationKind;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.ServiceCaller;
import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.IDocument;
import org.eclipse.pde.core.IBaseModel;
import org.eclipse.pde.core.plugin.ISharedExtensionsModel;
import org.eclipse.pde.internal.core.ICoreConstants;
import org.eclipse.pde.internal.core.PDECore;
import org.eclipse.pde.internal.core.bundle.BundleFragmentModel;
import org.eclipse.pde.internal.core.bundle.BundlePluginModel;
import org.eclipse.pde.internal.core.ibundle.IBundleModel;
import org.eclipse.pde.internal.core.ibundle.IBundlePluginModelBase;
import org.eclipse.pde.internal.core.text.build.BuildModel;
import org.eclipse.pde.internal.core.text.build.PropertiesTextChangeListener;
import org.eclipse.pde.internal.core.text.bundle.BundleModel;
import org.eclipse.pde.internal.core.text.bundle.BundleTextChangeListener;
import org.eclipse.pde.internal.core.text.plugin.FragmentModel;
import org.eclipse.pde.internal.core.text.plugin.PluginModel;
import org.eclipse.pde.internal.core.text.plugin.XMLTextChangeListener;
import org.eclipse.text.edits.MalformedTreeException;
import org.eclipse.text.edits.MultiTextEdit;
import org.eclipse.text.edits.TextEdit;
import org.eclipse.text.edits.TextEditGroup;
import org.osgi.framework.Constants;

/**
 * Applies {@link PluginFileModification}s to the manifest, plugin.xml and
 * build.properties of a plug-in, preserving the formatting of the files.
 */
public final class PluginFileModifications {

	static final String F_PROPERTIES = ".properties"; //$NON-NLS-1$

	// bundle / xml various Object[] indices
	private static final int F_Bi = 0; // the manifest.mf-related object will always be 1st
	private static final int F_Xi = 1; // the xml-related object will always be 2nd

	/**
	 * The edits to a file and their groups for a refactoring preview.
	 */
	public record FileEdit(IFile file, MultiTextEdit edit, List<TextEditGroup> groups) {
	}

	private PluginFileModifications() {
	}

	/**
	 * Applies the modification in the editor that has the file open, if there is
	 * one, and otherwise directly to the file. An open editor is saved, including
	 * its unsaved changes, possibly only after this method returns.
	 *
	 * NOTE: If a MANIFEST.MF file is specified in the PluginFileModification, a
	 * BundlePluginModel will be passed to the modification (not a BundleModel,
	 * which can be retrieved from the BundlePluginModel).
	 */
	public static void apply(PluginFileModification modification, IProgressMonitor monitor) {
		if (modification.getFile() == null) {
			return;
		}
		boolean[] modified = new boolean[1];
		ServiceCaller.callOnce(PluginFileModifications.class, IOpenEditorModifier.class,
				editors -> modified[0] = editors.modifyInOpenEditor(modification, monitor));
		if (!modified[0]) {
			applyToFiles(modification, monitor);
		}
	}

	/**
	 * Applies the modification to the files, regardless of any open editor.
	 */
	public static void applyToFiles(PluginFileModification modification, IProgressMonitor monitor) {
		generateEdits(modification, monitor, true);
	}

	/**
	 * Computes the edits of the modification without applying them.
	 */
	public static List<FileEdit> computeEdits(PluginFileModification modification, IProgressMonitor monitor) {
		return generateEdits(modification, monitor, false);
	}

	private static List<FileEdit> generateEdits(PluginFileModification modification, IProgressMonitor monitor,
			boolean performEdits) {
		List<FileEdit> edits = new ArrayList<>();
		// create own model, attach listeners and grab text edits
		ITextFileBufferManager manager = FileBuffers.getTextFileBufferManager();
		IFile[] files;
		if (modification.isFullBundleModification()) {
			files = new IFile[2];
			files[F_Bi] = modification.getManifestFile();
			files[F_Xi] = modification.getXMLFile();
		} else {
			files = new IFile[] {modification.getFile()};
		}
		// need to monitor number of successful buffer connections for disconnection purposes
		// @see } finally { statement
		int sc = 0;
		try {
			ITextFileBuffer[] buffers = new ITextFileBuffer[files.length];
			IDocument[] documents = new IDocument[files.length];
			for (int i = 0; i < files.length; i++) {
				if (files[i] == null || !files[i].exists()) {
					continue;
				}
				manager.connect(files[i].getFullPath(), LocationKind.NORMALIZE, monitor);
				sc++;
				buffers[i] = manager.getTextFileBuffer(files[i].getFullPath(), LocationKind.NORMALIZE);
				if (performEdits && buffers[i].isDirty()) {
					buffers[i].commit(monitor, true);
				}
				documents[i] = buffers[i].getDocument();
			}

			IBaseModel editModel;
			if (modification.isFullBundleModification()) {
				editModel = prepareBundlePluginModel(files, documents, !performEdits);
			} else if (documents[0] == null) {
				return List.of();
			} else {
				editModel = prepareAbstractEditingModel(files[0], documents[0], !performEdits);
			}

			modification.applyTo(editModel, monitor);

			IModelTextChangeListener[] listeners = gatherListeners(editModel);
			for (int i = 0; i < listeners.length; i++) {
				if (listeners[i] == null) {
					continue;
				}
				TextEdit[] currentEdits = listeners[i].getTextOperations();
				if (currentEdits.length > 0) {
					MultiTextEdit multi = new MultiTextEdit();
					multi.addChildren(currentEdits);
					if (performEdits) {
						multi.apply(documents[i]);
						buffers[i].commit(monitor, true);
					}
					// If the edits were performed right away (performEdits == true) then
					// all the names are null and we don't need the granular detail anyway.
					List<TextEditGroup> groups = new ArrayList<>();
					if (!performEdits) {
						for (TextEdit edit : currentEdits) {
							String name = listeners[i].getReadableName(edit);
							if (name != null) {
								groups.add(new TextEditGroup(name, edit));
							}
						}
					}
					edits.add(new FileEdit(files[i], multi, groups));
				}
			}
		} catch (CoreException | MalformedTreeException | BadLocationException e) {
			PDECore.logException(e, e.getMessage());
		} finally {
			// don't want to over-disconnect in case we ran into an exception during connections
			// dc <= sc stops this from happening
			int dc = 0;
			for (int i = 0; i < files.length && dc <= sc; i++) {
				if (files[i] == null || !files[i].exists()) {
					continue;
				}
				try {
					manager.disconnect(files[i].getFullPath(), LocationKind.NORMALIZE, monitor);
					dc++;
				} catch (CoreException e) {
					PDECore.log(e);
				}
			}
		}
		return edits;
	}

	private static IModelTextChangeListener createListener(String filename, IDocument doc, boolean generateEditNames) {
		if (filename.equals(ICoreConstants.PLUGIN_FILENAME_DESCRIPTOR) || filename.equals(ICoreConstants.FRAGMENT_FILENAME_DESCRIPTOR)) {
			return new XMLTextChangeListener(doc, generateEditNames);
		} else if (filename.equals(ICoreConstants.MANIFEST_FILENAME)) {
			return new BundleTextChangeListener(doc, generateEditNames);
		} else if (filename.endsWith(F_PROPERTIES)) {
			return new PropertiesTextChangeListener(doc, generateEditNames);
		}
		return null;
	}

	private static AbstractEditingModel prepareAbstractEditingModel(IFile file, IDocument doc, boolean generateEditNames) {
		AbstractEditingModel model;
		String filename = file.getName();
		if (filename.equals(ICoreConstants.MANIFEST_FILENAME)) {
			model = new BundleModel(doc, true);
		} else if (filename.equals(ICoreConstants.FRAGMENT_FILENAME_DESCRIPTOR)) {
			model = new FragmentModel(doc, true);
		} else if (filename.equals(ICoreConstants.PLUGIN_FILENAME_DESCRIPTOR)) {
			model = new PluginModel(doc, true);
		} else if (filename.endsWith(F_PROPERTIES)) {
			model = new BuildModel(doc, true);
		} else {
			return null;
		}
		model.setUnderlyingResource(file);
		try {
			model.load();
			IModelTextChangeListener listener = createListener(filename, doc, generateEditNames);
			model.addModelChangedListener(listener);
		} catch (CoreException e) {
			PDECore.log(e);
		}
		return model;
	}

	/**
	 * @return the {@link IBaseModel} for the new model
	 */
	private static IBaseModel prepareBundlePluginModel(IFile[] files, IDocument[] docs, boolean generateEditNames) {
		AbstractEditingModel[] models = new AbstractEditingModel[docs.length];

		boolean isFragment = false;
		models[F_Bi] = prepareAbstractEditingModel(files[F_Bi], docs[F_Bi], generateEditNames);
		if (models[F_Bi] instanceof IBundleModel) {
			isFragment = ((IBundleModel) models[F_Bi]).getBundle().getHeader(Constants.FRAGMENT_HOST) != null;
		}

		IBundlePluginModelBase pluginModel;
		if (isFragment) {
			pluginModel = new BundleFragmentModel();
		} else {
			pluginModel = new BundlePluginModel();
		}

		pluginModel.setBundleModel((IBundleModel) models[F_Bi]);
		if (files.length > F_Xi && files[F_Xi] != null) {
			models[F_Xi] = prepareAbstractEditingModel(files[F_Xi], docs[F_Xi], generateEditNames);
			pluginModel.setExtensionsModel((ISharedExtensionsModel) models[F_Xi]);
		}
		return pluginModel;
	}

	private static IModelTextChangeListener[] gatherListeners(IBaseModel editModel) {
		IModelTextChangeListener[] listeners = new IModelTextChangeListener[0];
		if (editModel instanceof AbstractEditingModel) {
			listeners = new IModelTextChangeListener[] {((AbstractEditingModel) editModel).getLastTextChangeListener()};
		}
		if (editModel instanceof IBundlePluginModelBase modelBase) {
			listeners = new IModelTextChangeListener[2];
			listeners[F_Bi] = gatherListener(modelBase.getBundleModel());
			listeners[F_Xi] = gatherListener(modelBase.getExtensionsModel());
			return listeners;
		}
		return listeners;
	}

	private static IModelTextChangeListener gatherListener(IBaseModel model) {
		if (model instanceof AbstractEditingModel) {
			return ((AbstractEditingModel) model).getLastTextChangeListener();
		}
		return null;
	}
}
