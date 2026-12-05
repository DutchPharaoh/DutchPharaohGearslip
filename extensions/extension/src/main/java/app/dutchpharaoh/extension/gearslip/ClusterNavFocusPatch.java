package app.dutchpharaoh.extension.gearslip;

import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Android Auto asks the car for navigation focus (NavFocusRequest, control message 13) when it starts
 * navigating; the car then shows the projected turns on its dashboard. Gearslip sends the turns, but never
 * asks for the focus.
 */
@SuppressWarnings("unused")
public final class ClusterNavFocusPatch {
    private static final int NAV_FOCUS_REQUEST = 13;
    private static final int NAV_FOCUS_NATIVE = 1;
    private static final int NAV_FOCUS_PROJECTED = 2;

    private static final int STATUS_NOT_NAVIGATING = 2;

    private static boolean projected;

    private ClusterNavFocusPatch() {
    }

    /** @param status the navigation status just sent: 1 navigating, 2 not navigating, 3 rerouting */
    public static void statusSent(Object clusterNav, int status) {
        try {
            boolean navigating = status != STATUS_NOT_NAVIGATING;
            if (navigating == projected) return;
            projected = navigating;
            Object runner = runner(clusterNav);
            if (runner == null) return;
            int focus = navigating ? NAV_FOCUS_PROJECTED : NAV_FOCUS_NATIVE;
            byte[] message = {0x08, (byte) focus}; // field 1 (focus type), varint
            Method send = runner.getClass().getMethod("send", int.class, byte[].class, boolean.class, int.class, int.class);
            send.invoke(runner, NAV_FOCUS_REQUEST, message, true, 0, 0);
            log("cluster: -> NavFocusRequest(" + (navigating ? "PROJECTED" : "NATIVE") + ")");
        } catch (Throwable t) {
            Log.e("DutchPharaoh", "statusSent", t);
        }
    }

    private static Object runner(Object clusterNav) throws Exception {
        Object lambda = clusterNav.getClass().getField("sendOnChannel").get(clusterNav);
        if (lambda == null) return null;
        for (Field field : lambda.getClass().getDeclaredFields()) {
            if (field.getType().getName().equals("app.seb3thehacker.gearslip.GearslipRunner")) {
                field.setAccessible(true);
                return field.get(lambda);
            }
        }
        return null;
    }

    private static void log(String message) {
        Log.i("DutchPharaoh", message);
        try {
            Class.forName("app.seb3thehacker.gearslip.GearslipLog")
                    .getMethod("write", String.class, String.class, String.class)
                    .invoke(null, "I", message, "APP");
        } catch (Throwable ignored) {
        }
    }
}
