package ds.annotations.test2;

import java.util.Map;

import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;

@Component(service = ActivateOnConstructorComponent.class)
public class ActivateOnConstructorComponent {

	public ActivateOnConstructorComponent() {
	}

	@Activate
	public ActivateOnConstructorComponent(Map<String, Object> properties) {
	}
}
