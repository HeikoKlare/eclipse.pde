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
package org.eclipse.pde.internal.ui.util;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.pde.internal.core.text.IOpenEditorModifier;
import org.eclipse.pde.internal.core.text.PluginFileModification;
import org.osgi.service.component.annotations.Component;

@Component
public class OpenEditorModifier implements IOpenEditorModifier {

	@Override
	public boolean modifyInOpenEditor(PluginFileModification modification, IProgressMonitor monitor) {
		return PDEModelUtility.modifyInOpenEditor(modification, () -> true, monitor);
	}
}
