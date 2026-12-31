package patchbay.mods.grid_add_preset;

import java.lang.reflect.Method;

/**
 * Designer: Grid's entry point ({@code gridbuilder.api.GridDesigner}), reached by reflection so this mod loads and Add
 * to Open Grid works without it: Make Device and Fuse into Module show only while it is installed.
 */
final class Designer {
    private static final String CLASS = "gridbuilder.api.GridDesigner";
    private static boolean looked;
    private static Class<?> api;

    private Designer() {
    }

    static boolean installed() {
        return api() != null;
    }

    /** Null when the editor opened, else why not (or why Designer: Grid can't). */
    static String openDevice(String preset, Object widget) {
        return call("openDevice", new Class<?>[] {String.class, Object.class}, preset, widget);
    }

    /** As above, for a module of the preset's whole Grid, which the first Build puts in {@code grid}. */
    static String openModule(String preset, Object grid, Object widget) {
        return call("openModule", new Class<?>[] {String.class, Object.class, Object.class}, preset, grid, widget);
    }

    private static String call(String name, Class<?>[] types, Object... args) {
        Class<?> c = api();
        if (c == null) return "Designer: Grid isn't installed";
        try {
            Method m = c.getMethod(name, types);
            return (String) m.invoke(null, args);
        } catch (java.lang.reflect.InvocationTargetException e) {
            AddPreset.MOD.log("Designer: Grid's " + name + " failed", e.getCause());
            return String.valueOf(e.getCause());
        } catch (Throwable t) {
            AddPreset.MOD.log("Designer: Grid's " + name + " can't be called", t);
            return "this version of Designer: Grid can't be called (" + t.getClass().getSimpleName() + ")";
        }
    }

    private static synchronized Class<?> api() {
        if (!looked) {
            looked = true;
            for (ClassLoader l : new ClassLoader[] {Designer.class.getClassLoader(), Thread.currentThread().getContextClassLoader()}) {
                try {
                    api = Class.forName(CLASS, true, l);
                    break;
                } catch (Throwable t) {
                    // not there, or the next loader
                }
            }
        }
        return api;
    }
}
