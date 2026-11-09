/*******************************************************************************
 *  Copyright (c) 2026 Vector Informatik GmbH and others.
 *
 *  This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  which accompanies this distribution, and is available at
 *  https://www.eclipse.org/legal/epl-2.0/
 *
 *  SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.pde.internal.ui.search.dependencies;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.jdt.core.IJavaProject;
import org.eclipse.jdt.core.IType;
import org.eclipse.jdt.core.JavaCore;
import org.eclipse.jdt.core.JavaModelException;
import org.eclipse.pde.core.plugin.IFragmentModel;
import org.eclipse.pde.core.plugin.IPluginAttribute;
import org.eclipse.pde.core.plugin.IPluginElement;
import org.eclipse.pde.core.plugin.IPluginExtension;
import org.eclipse.pde.core.plugin.IPluginModelBase;
import org.eclipse.pde.core.plugin.IPluginParent;
import org.eclipse.pde.internal.core.PDECore;
import org.eclipse.pde.internal.core.ischema.IMetaAttribute;
import org.eclipse.pde.internal.core.ischema.ISchema;
import org.eclipse.pde.internal.core.plugin.ExternalFragmentModel;
import org.eclipse.pde.internal.core.plugin.ExternalPluginModel;
import org.eclipse.pde.internal.core.plugin.ExternalPluginModelBase;
import org.eclipse.pde.internal.core.natures.PluginProject;
import org.eclipse.pde.internal.core.project.PDEProject;
import org.eclipse.pde.internal.core.schema.ExtensionInspector;
import org.eclipse.pde.internal.ui.PDEPlugin;

/**
 * Finds the packages of Java types that a bundle references in the extensions
 * of its plugin.xml/fragment.xml. The extension registry instantiates them
 * reflectively, so no compiled class refers to them.
 * <p>
 * Where the extension point's schema is available, only attributes that it
 * declares to be of the kind java are considered, and the package is everything
 * before the last dot of the binary type name. For an extension point without
 * a schema, every attribute value and element text is resolved on the class
 * path of the project, and the package of each type it resolves to is taken.
 */
public final class ExtensionPackageFinder {

	private ExtensionPackageFinder() { // static utility
	}

	/**
	 * Returns the packages of all types that the extensions of the given model
	 * reference in its plugin.xml/fragment.xml.
	 */
	public static Set<String> findPackagesInExtensions(IPluginModelBase model) {
		IResource resource = model.getUnderlyingResource();
		if (resource == null) {
			return Set.of();
		}
		IProject project = resource.getProject();
		IPluginModelBase extensionsModel = loadExtensionsModel(model, project);
		if (extensionsModel == null) {
			return Set.of();
		}
		IJavaProject javaProject = PluginProject.isJavaProject(project) ? JavaCore.create(project) : null;
		return Arrays.stream(extensionsModel.getPluginBase().getExtensions())
				.flatMap(extension -> findPackages(extension, javaProject)).collect(Collectors.toSet());
	}

	/**
	 * Loads the extensions from the file into an external model, because a
	 * workspace model takes them from the extension registry, which omits
	 * extensions of unresolvable points (see PluginBase#processChild).
	 */
	private static IPluginModelBase loadExtensionsModel(IPluginModelBase model, IProject project) {
		boolean isFragment = model instanceof IFragmentModel;
		IFile file = isFragment ? PDEProject.getFragmentXml(project) : PDEProject.getPluginXml(project);
		if (!file.exists()) {
			return null;
		}
		ExternalPluginModelBase extensionsModel = isFragment ? new ExternalFragmentModel() : new ExternalPluginModel();
		IPath location = project.getLocation();
		if (location != null) {
			extensionsModel.setInstallLocation(location.toOSString());
		}
		try (InputStream stream = new BufferedInputStream(file.getContents(true))) {
			extensionsModel.load(stream, false);
		} catch (CoreException | IOException e) {
			// otherwise dependencies needed by extensions are silently reported as unused
			PDEPlugin.logException(e);
			return null;
		}
		return extensionsModel.isLoaded() ? extensionsModel : null;
	}

	private static Stream<String> findPackages(IPluginExtension extension, IJavaProject javaProject) {
		ISchema schema = PDECore.getDefault().getSchemaRegistry().getSchema(extension.getPoint());
		// a schema that declares no element at all provides no information
		// about the attributes and is thus of no more use than none
		if (schema != null && schema.getElementCount() > 0) {
			return new ExtensionInspector(schema).findAttributes(extension, IMetaAttribute.JAVA)
					.flatMap(attribute -> findPackageOfType(attribute.getValue()).stream());
		}
		return javaProject != null ? findPackagesOfResolvableValues(extension, javaProject) : Stream.empty();
	}

	/**
	 * Without a schema, it is unknown which values hold a type, so every value
	 * is resolved on the class path, the way the extension registry finds the
	 * class at runtime. This retains a dependency for a value that is not meant
	 * to be a type but happens to name one, which is harmless compared to
	 * removing a dependency that is required at runtime.
	 */
	private static Stream<String> findPackagesOfResolvableValues(IPluginParent parent, IJavaProject javaProject) {
		return Arrays.stream(parent.getChildren()).filter(IPluginElement.class::isInstance)
				.map(IPluginElement.class::cast)
				.flatMap(element -> Stream.concat(
						Stream.concat(Arrays.stream(element.getAttributes()).map(IPluginAttribute::getValue),
								Stream.of(element.getText()))
								.flatMap(value -> findPackageOfResolvedType(value, javaProject).stream()),
						findPackagesOfResolvableValues(element, javaProject)));
	}

	private static Optional<String> findPackageOfResolvedType(String value, IJavaProject javaProject) {
		if (value == null || value.isBlank()) {
			return Optional.empty();
		}
		// member types are separated by a dot rather than by a dollar here
		String typeName = stripInitializationData(value).replace('$', '.');
		try {
			IType type = javaProject.findType(typeName);
			if (type == null || !type.exists()) {
				return Optional.empty();
			}
			String packageName = type.getPackageFragment().getElementName();
			return packageName.isEmpty() ? Optional.empty() : Optional.of(packageName);
		} catch (JavaModelException e) {
			PDEPlugin.logException(e);
			return Optional.empty();
		}
	}

	/**
	 * Returns the package of the referenced type, or none for the default
	 * package, which no dependency can provide.
	 */
	private static Optional<String> findPackageOfType(String value) {
		if (value == null) {
			return Optional.empty();
		}
		String typeName = stripInitializationData(value);
		int packageSeparatorIndex = typeName.lastIndexOf('.');
		return packageSeparatorIndex > 0 ? Optional.of(typeName.substring(0, packageSeparatorIndex))
				: Optional.empty();
	}

	private static String stripInitializationData(String value) {
		// the value may have the form typeName:initializationData
		String typeName = value.trim();
		int initializationDataIndex = typeName.indexOf(':');
		return initializationDataIndex != -1 ? typeName.substring(0, initializationDataIndex).trim() : typeName;
	}

}
