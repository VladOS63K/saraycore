package org.raspizdai.saraycore.oc.component;

import li.cil.oc.api.machine.Arguments;
import li.cil.oc.api.machine.Callback;
import li.cil.oc.api.machine.Context;
import li.cil.oc.api.network.Visibility;
import li.cil.oc.api.prefab.AbstractManagedEnvironment;

/**
 * Example custom OpenComputers component.
 *
 * <p>When the matching item (see {@link
 * org.raspizdai.saraycore.oc.driver.ExampleComponentDriver}) is placed in a
 * computer's upgrade slot, this environment is created and its
 * {@code @Callback} methods become callable from Lua:</p>
 * <pre>
 *   local example = component.example
 *   print(example.greet("Saray"))  --&gt; Hello, Saray!
 * </pre>
 *
 * <p>Add more {@code @Callback} methods here to expose your own behaviour.
 * The component name passed to {@code withComponent} is what
 * {@code component.&lt;name&gt;} resolves to in Lua.</p>
 */
public class ExampleComponent extends AbstractManagedEnvironment {
    public static final String NAME = "example";

    public ExampleComponent() {
        setNode(li.cil.oc.api.Network.newNode(this, Visibility.Network)
                .withComponent(NAME)
                .create());
    }

    @Callback(value = "greet", direct = true)
    public Object[] greet(Context context, Arguments arguments) throws Exception {
        String name = arguments.count() > 0 ? arguments.checkString(0) : "world";
        return new Object[]{"Hello, " + name + "!"};
    }
}
