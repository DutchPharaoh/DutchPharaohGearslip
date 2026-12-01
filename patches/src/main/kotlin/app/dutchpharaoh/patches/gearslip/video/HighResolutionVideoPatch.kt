package app.dutchpharaoh.patches.gearslip.video

import app.dutchpharaoh.patches.shared.Constants.COMPATIBILITY_GEARSLIP
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.getFreeRegisterProvider
import app.morphe.patcher.util.getReference
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val EXTENSION_CLASS = "Lapp/dutchpharaoh/extension/gearslip/HighResolutionPatch;"

/**
 * Gearslip 0.4.0-alpha keeps touch coordinates and video pixels 1:1. On a car whose touchscreen
 * reports 800x480, such as the 2025 Hyundai Kona, it picks the 800x480 video format although
 * the car also offers 1920x1080, and the car upscales the small picture.
 *
 * This patch picks the largest offered format up to 1920x1080 and scales every touch from the
 * touchscreen's size to the video frame, as Android Auto does. A resolution set for the car in
 * vehicles.json still wins.
 */
@Suppress("unused")
val highResolutionVideoPatch = patch(
    name = "High resolution video",
    description = "Uses the car's sharpest video format, up to 1920x1080, on cars whose touchscreen " +
        "reports a smaller size, and scales touches to match.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_GEARSLIP)

    extendWith("extensions/extension.mpe")

    execute {
        // 1. Remember the touchscreen size the car reports.
        InputServiceFingerprint.let { fingerprint ->
            val (readMatch, storeMatch) = fingerprint.instructionMatches
            val inputServiceRegister = readMatch.getInstruction<TwoRegisterInstruction>().registerB

            fingerprint.method.addInstruction(
                storeMatch.index + 1,
                "invoke-static { v$inputServiceRegister }, " +
                    "$EXTENSION_CLASS->setInputService(Ljava/lang/Object;)V",
            )
        }

        // 2. Pick the largest video format.
        SelectVideoConfigFingerprint.let { fingerprint ->
            val storeMatch = fingerprint.instructionMatches.first()
            val store = storeMatch.getInstruction<TwoRegisterInstruction>()
            val indexRegister = store.registerA
            val runnerRegister = store.registerB

            fingerprint.method.apply {
                // Insert after the store: branches jump straight to the store instruction,
                // so code placed before it would be skipped. Store the new choice again, and
                // keep it in the index register so the log line shows it.
                val insertIndex = storeMatch.index + 1
                val registers = getFreeRegisterProvider(insertIndex, 2, indexRegister, runnerRegister)
                val configsRegister = registers.getFreeRegister4Bit()
                val profileRegister = registers.getFreeRegister4Bit()

                addInstructions(
                    insertIndex,
                    """
                        iget-object v$configsRegister, v$runnerRegister, $GEARSLIP_RUNNER->videoConfigs:Ljava/util/List;
                        iget-object v$profileRegister, v$runnerRegister, $GEARSLIP_RUNNER->vehicleProfile:Lapp/seb3thehacker/gearslip/VehicleProfile;
                        invoke-static { v$indexRegister, v$configsRegister, v$profileRegister }, $EXTENSION_CLASS->chooseConfig(Ljava/lang/Integer;Ljava/util/List;Ljava/lang/Object;)Ljava/lang/Integer;
                        move-result-object v$indexRegister
                        iput-object v$indexRegister, v$runnerRegister, $GEARSLIP_RUNNER->selectedConfigIndex:Ljava/lang/Integer;
                    """,
                )
            }
        }

        // 3. Scale every parsed touch to the video frame.
        CarTouchFingerprint.method.apply {
            val touchCalls = instructions.withIndex().filter { (_, instruction) ->
                if (instruction.opcode != Opcode.INVOKE_STATIC) return@filter false
                val reference = instruction.getReference<MethodReference>() ?: return@filter false
                reference.returnType == INPUT_TOUCH &&
                    reference.parameterTypes.map { it.toString() } == listOf("[B", "Lkotlin/Pair;", "I", "I")
            }.map { it.index }

            if (touchCalls.isEmpty()) throw PatchException("Touch parser call not found")

            // Highest index first, so earlier indices stay valid.
            touchCalls.sortedDescending().forEach { callIndex ->
                val call = getInstruction<FiveRegisterInstruction>(callIndex)
                val moveResultIndex = callIndex + 1
                val moveResult = getInstruction(moveResultIndex)
                if (moveResult.opcode != Opcode.MOVE_RESULT_OBJECT) {
                    throw PatchException("Unexpected instruction after the touch parser: ${moveResult.opcode}")
                }
                val touchRegister = (moveResult as OneRegisterInstruction).registerA

                // invoke-static {bytes, pixelSize, left, top}
                addInstruction(
                    moveResultIndex + 1,
                    "invoke-static { v$touchRegister, v${call.registerD}, v${call.registerE}, v${call.registerF} }, " +
                        "$EXTENSION_CLASS->scaleTouch(Ljava/lang/Object;Ljava/lang/Object;II)V",
                )
            }
        }
    }
}
