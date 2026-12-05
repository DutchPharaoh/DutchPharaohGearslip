package app.dutchpharaoh.patches.gearslip.cluster

import app.dutchpharaoh.patches.shared.Constants.COMPATIBILITY_GEARSLIP
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.fieldAccess
import app.morphe.patcher.literal
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction

private const val EXTENSION_CLASS = "Lapp/dutchpharaoh/extension/gearslip/ClusterNavFocusPatch;"
private const val CLUSTER_NAV = "Lapp/seb3thehacker/gearslip/car/ClusterNav;"

/** `ClusterNav.tick()`: sends the navigation status (navigating / not navigating / rerouting) to the car. */
internal object ClusterStatusFingerprint : Fingerprint(
    definingClass = CLUSTER_NAV,
    name = "tick",
    filters = listOf(
        literal(0x8003),
        fieldAccess(definingClass = CLUSTER_NAV, name = "sentStatus", type = "I"),
    ),
)

@Suppress("unused")
val clusterNavFocusPatch = patch(
    name = "Directions on the car's dashboard",
    description = "Claims the car's navigation focus while an app navigates, as Android Auto does, so the car shows " +
        "the turns and distances Gearslip sends on its dashboard (instrument cluster).",
    default = true,
) {
    compatibleWith(COMPATIBILITY_GEARSLIP)

    extendWith("extensions/extension.mpe")

    execute {
        ClusterStatusFingerprint.let {
            val store = it.instructionMatches.last().index
            val status = it.method.getInstruction<TwoRegisterInstruction>(store).registerA
            val clusterNav = it.method.getInstruction<TwoRegisterInstruction>(store).registerB
            it.method.addInstruction(
                store + 1,
                "invoke-static { v$clusterNav, v$status }, $EXTENSION_CLASS->statusSent(Ljava/lang/Object;I)V",
            )
        }
    }
}
