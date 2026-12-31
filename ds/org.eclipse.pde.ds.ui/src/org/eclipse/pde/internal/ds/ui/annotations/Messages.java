/*******************************************************************************
 * Copyright (c) 2012, 2017 Ecliptical Software Inc. and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Ecliptical Software Inc. - initial API and implementation
 *******************************************************************************/
package org.eclipse.pde.internal.ds.ui.annotations;

import org.eclipse.osgi.util.NLS;

public class Messages extends NLS {

	private static final String BUNDLE_NAME = "org.eclipse.pde.internal.ds.ui.annotations.messages"; //$NON-NLS-1$

	public static String BuildPathMarkerResolutionGenerator_additionalBundleResolution_description;

	public static String BuildPathMarkerResolutionGenerator_additionalBundleResolution_label;

	public static String BuildPathMarkerResolutionGenerator_extraLibraryResolution_description;

	public static String BuildPathMarkerResolutionGenerator_extraLibraryResolution_label;

	public static String BuildPathMarkerResolutionGenerator_packageImportResolution_description;

	public static String BuildPathMarkerResolutionGenerator_packageImportResolution_label;

	public static String DSAnnotationPublicModifierMarkerResolutionGenerator_description;

	public static String DSAnnotationPublicModifierMarkerResolutionGenerator_label;

	public static String DSAnnotationPropertyPage_classpathCheckbox_text;

	public static String DSAnnotationPropertyPage_enableCheckbox_text;

	public static String DSAnnotationPropertyPage_errorLevelError;

	public static String DSAnnotationPropertyPage_errorLevelLabel_text;

	public static String DSAnnotationPropertyPage_errorLevelIgnore;

	public static String DSAnnotationPropertyPage_errorLevelWarning;

	public static String DSAnnotationPropertyPage_errorMessage_path;

	public static String DSAnnotationPropertyPage_missingUnbindMethodLevelLabel_text;

	public static String DSAnnotationPropertyPage_pathLabel_text;

	public static String DSAnnotationPropertyPage_projectCheckbox_text;

	public static String DSAnnotationPropertyPage_workspaceLink_text;

	public static String DSAnnotationPropertyPage_enableBAPLGenerationLabel_text;

	public static String DSAnnotationPropertyPage_specVersionLabel_text;

	public static String DSAnnotationPropertyPage_specVersionNotFullySupported;

	public static String UpgradeDSAnnotationsResolution_description;

	public static String UpgradeDSAnnotationsResolution_label;

	static {
		// initialize resource bundle
		NLS.initializeMessages(BUNDLE_NAME, Messages.class);
	}

	private Messages() {
		super();
	}
}
