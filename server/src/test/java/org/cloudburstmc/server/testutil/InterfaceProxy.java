package org.cloudburstmc.server.testutil;

import com.google.common.base.Defaults;
import com.google.common.primitives.Primitives;
import lombok.experimental.UtilityClass;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.function.BiFunction;

import static java.util.Objects.requireNonNull;

@UtilityClass
public class InterfaceProxy {

    public static <T> T create(Class<T> type) {
        return create(type, Map.of());
    }

    public static <T> T create(Class<T> type, Map<String, ?> returnValues) {
        requireNonNull(returnValues, "returnValues");
        return create(type, (method, _) -> invoke(method, returnValues));
    }

    public static <T> T create(Class<T> type, BiFunction<Method, Object[], Object> handler) {
        requireNonNull(handler, "handler");
        return create(type, (_, method, arguments) -> handler.apply(method, arguments));
    }

    public static <T> T create(Class<T> type, InvocationHandler handler) {
        requireNonNull(type, "type");
        requireNonNull(handler, "handler");
        if (!type.isInterface()) {
            throw new IllegalArgumentException(type.getName() + " is not an interface");
        }

        Object proxy = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (instance, method, arguments) -> method.getDeclaringClass() == Object.class
                        ? invokeObjectMethod(instance, method, arguments, type)
                        : handler.invoke(instance, method, arguments));
        return type.cast(proxy);
    }

    private static Object invokeObjectMethod(Object proxy, Method method, Object[] arguments, Class<?> type) {
        return switch (method.getName()) {
            case "equals" -> arguments != null && arguments.length == 1 && proxy == arguments[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "toString" -> "InterfaceProxy[" + type.getName() + "]";
            default -> throw new IllegalStateException("Unsupported Object method: " + method);
        };
    }

    private static Object invoke(Method method, Map<String, ?> returnValues) {
        if (!returnValues.containsKey(method.getName())) {
            return Defaults.defaultValue(method.getReturnType());
        }

        Object returnValue = returnValues.get(method.getName());
        if (returnValue != null && !Primitives.wrap(method.getReturnType()).isInstance(returnValue)) {
            throw new IllegalStateException("Configured return value for " + method + " has type " + returnValue.getClass().getName());
        }

        return returnValue;
    }
}
