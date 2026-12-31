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
package org.eclipse.pde.internal.core.text;

import org.eclipse.core.runtime.IProgressMonitor;

/**
 * Service that gives {@link PluginFileModifications} access to open editors. It is
 * absent in an installation without UI.
 */
public interface IOpenEditorModifier {

	/**
	 * Applies the modification via the editor that has its file open and saves
	 * that editor.
	 *
	 * @return <code>true</code> if the editor takes over the modification,
	 *         possibly asynchronously in the UI thread, <code>false</code> if no
	 *         editor has the file open, so that the caller has to modify the file
	 *         itself
	 */
	boolean modifyInOpenEditor(PluginFileModification modification, IProgressMonitor monitor);
}
