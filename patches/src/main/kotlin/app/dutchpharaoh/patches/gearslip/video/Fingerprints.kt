package app.dutchpharaoh.patches.gearslip.video

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.fieldAccess
import app.morphe.patcher.methodCall
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.Opcode

internal const val GEARSLIP_RUNNER = "Lapp/seb3thehacker/gearslip/GearslipRunner;"
internal const val INPUT_SERVICE = "Lapp/seb3thehacker/gearslip/ServiceDiscovery\$InputService;"
internal const val INPUT_TOUCH = "Lapp/seb3thehacker/gearslip/protocol/InputProtocol\$Touch;"

/**
 * Stores the touchscreen size from the car's input service:
 * `this.touchWidth = inputService.touchWidth`.
 */
internal object InputServiceFingerprint : Fingerprint(
    definingClass = GEARSLIP_RUNNER,
    filters = listOf(
        fieldAccess(
            definingClass = INPUT_SERVICE,
            name = "touchWidth",
            type = "I",
            opcode = Opcode.IGET,
        ),
        fieldAccess(
            definingClass = GEARSLIP_RUNNER,
            name = "touchWidth",
            type = "I",
            opcode = Opcode.IPUT,
        ),
    ),
)

/**
 * Picks the video format: `this.selectedConfigIndex = index`, followed by the log line
 * "selected config index ...".
 */
internal object SelectVideoConfigFingerprint : Fingerprint(
    definingClass = GEARSLIP_RUNNER,
    filters = listOf(
        fieldAccess(
            definingClass = GEARSLIP_RUNNER,
            name = "selectedConfigIndex",
            type = "Ljava/lang/Integer;",
            opcode = Opcode.IPUT_OBJECT,
        ),
        string("selected config index "),
    ),
)

/**
 * Handles a touch from the car. Parses it with the (R8 renamed) static
 * `touch(byte[], Pair, int, int): InputProtocol$Touch`.
 */
internal object CarTouchFingerprint : Fingerprint(
    definingClass = GEARSLIP_RUNNER,
    filters = listOf(
        methodCall(
            parameters = listOf("[B", "Lkotlin/Pair;", "I", "I"),
            returnType = INPUT_TOUCH,
        ),
    ),
)
