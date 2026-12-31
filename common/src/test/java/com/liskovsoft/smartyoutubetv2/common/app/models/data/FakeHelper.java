package com.liskovsoft.smartyoutubetv2.common.app.models.data;

import java.lang.reflect.Proxy;

public class FakeHelper {
    /**
     * @param values method name, return value, ...
     */
    @SuppressWarnings("unchecked")
    public static <T> T fake(Class<T> type, Object... values) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            for (int i = 0; i < values.length; i += 2) {
                if (method.getName().equals(values[i])) {
                    return values[i + 1];
                }
            }

            Class<?> result = method.getReturnType();

            if (method.getName().equals("equals")) {
                return proxy == args[0];
            }

            return result == boolean.class ? (Object) false : result == int.class ? (Object) 0 :
                    result == long.class ? (Object) 0L : result == float.class ? (Object) 0f : null;
        });
    }
}
