package app.dutchpharaoh.extension.gearslip;

import android.util.Log;

import java.util.Collections;
import java.util.List;

/**
 * The navigation template should show a step's lanes image, which takes priority over its lane list
 * (that list is meant for clusters and HUDs). Gearslip draws the list and uses the image only without
 * one. Waze sends a single placeholder lane in the list, so the lanes are hidden when there is an image.
 */
@SuppressWarnings("unused")
public final class LanesImagePatch {
    private LanesImagePatch() {
    }

    private static String lastStepInfo;

    /** @param step an androidx.car.app.navigation.model.Step */
    public static List<?> lanes(Object step) {
        logStep(step);
        try {
            if (step.getClass().getMethod("getLanesImage").invoke(step) != null) return Collections.emptyList();
            return (List<?>) step.getClass().getMethod("getLanes").invoke(step);
        } catch (Throwable t) {
            Log.e("DutchPharaoh", "lanes", t);
            return Collections.emptyList();
        }
    }

    /** Diagnostics: logs what the app sends for the maneuver, whenever it changes. */
    private static void logStep(Object step) {
        try {
            Object maneuver = step.getClass().getMethod("getManeuver").invoke(step);
            String type = "-";
            String icon = "none";
            if (maneuver != null) {
                type = String.valueOf(maneuver.getClass().getMethod("getType").invoke(maneuver));
                icon = describe(maneuver.getClass().getMethod("getIcon").invoke(maneuver));
            }
            List<?> lanes = (List<?>) step.getClass().getMethod("getLanes").invoke(step);
            Object cue = step.getClass().getMethod("getCue").invoke(step);
            String info = "maneuver type=" + type + " icon=" + icon
                    + " lanes=" + (lanes == null ? 0 : lanes.size())
                    + " lanesImage=" + describe(step.getClass().getMethod("getLanesImage").invoke(step))
                    + " cue=" + cue;
            if (info.equals(lastStepInfo)) return;
            lastStepInfo = info;
            Log.i("DutchPharaoh", info);
            Class.forName("app.seb3thehacker.gearslip.GearslipLog")
                    .getMethod("write", String.class, String.class, String.class)
                    .invoke(null, "I", "nav: " + info, "APP");
        } catch (Throwable t) {
            Log.e("DutchPharaoh", "logStep", t);
        }
    }

    private static String describe(Object carIcon) {
        if (carIcon == null) return "none";
        try {
            Object icon = carIcon.getClass().getMethod("getIcon").invoke(carIcon);
            if (icon == null) return "type" + carIcon.getClass().getMethod("getType").invoke(carIcon);
            int iconType = (Integer) icon.getClass().getMethod("getType").invoke(icon);
            if (iconType == 2) { // resource
                return "res:" + icon.getClass().getMethod("getResPackage").invoke(icon)
                        + "/0x" + Integer.toHexString((Integer) icon.getClass().getMethod("getResId").invoke(icon));
            }
            if (iconType == 1 || iconType == 5) {
                Object bitmap = icon.getClass().getMethod("getBitmap").invoke(icon);
                if (bitmap instanceof android.graphics.Bitmap) {
                    android.graphics.Bitmap b = (android.graphics.Bitmap) bitmap;
                    return "bitmap " + b.getWidth() + "x" + b.getHeight();
                }
                return "bitmap";
            }
            return "iconType" + iconType;
        } catch (Throwable t) {
            return "?" + t.getClass().getSimpleName();
        }
    }
}
