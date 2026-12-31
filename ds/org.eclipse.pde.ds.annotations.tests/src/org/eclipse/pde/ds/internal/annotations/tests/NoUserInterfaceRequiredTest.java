package org.eclipse.pde.ds.internal.annotations.tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashSet;
import java.util.Set;

import org.eclipse.pde.ds.internal.annotations.DSAnnotationCompilationParticipant;
import org.junit.jupiter.api.Test;
import org.osgi.framework.Constants;
import org.osgi.framework.FrameworkUtil;
import org.osgi.framework.wiring.BundleWire;
import org.osgi.framework.wiring.BundleWiring;

@SuppressWarnings("restriction")
public class NoUserInterfaceRequiredTest {

	@Test
	public void generatorRequiresNoUIBundle() {
		Set<String> required = new LinkedHashSet<>();
		collectRequiredBundles(
				FrameworkUtil.getBundle(DSAnnotationCompilationParticipant.class).adapt(BundleWiring.class), required);

		assertThat(required).contains("org.eclipse.pde.core").doesNotContain("org.eclipse.swt", "org.eclipse.jface",
				"org.eclipse.ui", "org.eclipse.ui.workbench");
	}

	private static void collectRequiredBundles(BundleWiring wiring, Set<String> required) {
		for (BundleWire wire : wiring.getRequiredWires(null)) {
			String resolution = wire.getRequirement().getDirectives().get(Constants.RESOLUTION_DIRECTIVE);
			BundleWiring provider = wire.getProviderWiring();
			if (!Constants.RESOLUTION_OPTIONAL.equals(resolution)
					&& required.add(provider.getBundle().getSymbolicName())) {
				collectRequiredBundles(provider, required);
			}
		}
	}
}
