package com.etrisad.zenith.ui.components.pausepoint

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Nature
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.random.Random

enum class PausePointTaskType(val displayName: String, val description: String, val icon: ImageVector) {
    WAITING(AppStringsHolder.current.t(StringKey.Text.waiting), AppStringsHolder.current.t(StringKey.Text.waitForASetDurationBefore), Icons.Outlined.AccessTime),
    BREATHING(AppStringsHolder.current.t(StringKey.Text.breathing), AppStringsHolder.current.t(StringKey.Text.followABreathingExercise), Icons.Outlined.Nature),
    WALK(AppStringsHolder.current.t(StringKey.Text.walk), AppStringsHolder.current.t(StringKey.Text.walkACertainNumberOfSteps), Icons.AutoMirrored.Outlined.DirectionsWalk),
    QR_SCAN(AppStringsHolder.current.t(StringKey.Text.qrScan), AppStringsHolder.current.t(StringKey.Text.scanAQrCode), Icons.Outlined.QrCodeScanner),
    NFC_SCAN(AppStringsHolder.current.t(StringKey.Text.nfcScan), AppStringsHolder.current.t(StringKey.Text.scanARegisteredNfcTag), Icons.Outlined.Nfc),
    NUMBER_SLIDE(AppStringsHolder.current.t(StringKey.Text.numberSlide), AppStringsHolder.current.t(StringKey.PausePoint.slideTiles), Icons.Outlined.GridView),
    SWITCH(AppStringsHolder.current.t(StringKey.Text.switchPuzzle), AppStringsHolder.current.t(StringKey.Text.matchTheSwitchSequence), Icons.Outlined.ToggleOn),
    COUNTING(AppStringsHolder.current.t(StringKey.Text.counting), AppStringsHolder.current.t(StringKey.Text.completeACountingExercise), Icons.Outlined.FitnessCenter),
    TYPING(AppStringsHolder.current.t(StringKey.Text.typing), AppStringsHolder.current.t(StringKey.Text.typeASpecificTextCorrectly), Icons.Outlined.Keyboard),
    MATH(AppStringsHolder.current.t(StringKey.Text.math), AppStringsHolder.current.t(StringKey.Text.solveAQuickMathProblem), Icons.Outlined.Calculate),
    CHOOSE_APP(AppStringsHolder.current.t(StringKey.Text.chooseApp), AppStringsHolder.current.t(StringKey.Text.openASuggestedGoalApp), Icons.Outlined.TouchApp)
}

sealed class PausePointTask {
    abstract val type: PausePointTaskType
    abstract val instruction: String

    data class Waiting(
        val durationSeconds: Int = 15
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.WAITING
        override val instruction get() = AppStringsHolder.current.t(StringKey.Text.waitForSecondsBeforeProceeding, durationSeconds)
    }

    data class Breathing(
        val rounds: Int = 3
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.BREATHING
        override val instruction get() = AppStringsHolder.current.t(StringKey.Text.takeDeepBreaths, rounds)
    }

    data class Walk(
        val steps: Int = 10
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.WALK
        override val instruction get() = AppStringsHolder.current.t(StringKey.Text.takeStepsAwayAndBack, steps)
    }

    data class QrScan(
        val code: String = "PAUSE-${Random.nextInt(100000, 999999)}",
        val validCodes: List<String> = emptyList(),
        val acceptAny: Boolean = false
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.QR_SCAN
        override val instruction get() =
            if (validCodes.isNotEmpty()) AppStringsHolder.current.t(StringKey.Text.scanAQrCodeThatMatches)
            else AppStringsHolder.current.t(StringKey.Text.scanTheQrCodeToProceed)
    }

    data class NfcScan(
        val validTagIds: List<String> = emptyList(),
        val acceptAny: Boolean = false
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.NFC_SCAN
        override val instruction get() =
            if (validTagIds.isNotEmpty()) AppStringsHolder.current.t(StringKey.Text.tapOneOfYourRegisteredNfc)
            else AppStringsHolder.current.t(StringKey.Text.tapAnNfcTagToProceed)
    }

    data class NumberSlide(
        val size: Int = 3
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.NUMBER_SLIDE
        override val instruction get() = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.PausePoint.slideTiles)
    }

    data class Switch(
        val leverCount: Int = 4,
        val timeoutSeconds: Int? = null
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.SWITCH
        override val instruction get() = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.PausePoint.matchSwitch)
    }

    data class Math(
        val maxOperand: Int = 20,
        val operator: MathOperator = MathOperator.ADD
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.MATH
        override val instruction get() = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.PausePoint.solveMath)
    }

    data class Counting(
        val targetNumber: Int = Random.nextInt(5, 21),
        val label: String = ""
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.COUNTING
        override val instruction get() = if (label.isNotEmpty()) com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.PausePoint.doCount, targetNumber, label) else com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.PausePoint.countTo, targetNumber)
    }

    data class Typing(
        val sentence: String = sentencePool.random()
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.TYPING
        override val instruction get() = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.PausePoint.typeSentence)
    }

    data class ChooseApp(
        val suggestedPackage: String = "",
        val suggestedAppName: String = AppStringsHolder.current.t(StringKey.Text.aProductiveApp)
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.CHOOSE_APP
        override val instruction get() = AppStringsHolder.current.t(StringKey.Text.openInstead, suggestedAppName)
    }

    companion object {
        val sentencePool = listOf(
            AppStringsHolder.current.t(StringKey.Text.stayFocusedAndMindful),
            AppStringsHolder.current.t(StringKey.Text.smallStepsLeadToBigChanges),
            AppStringsHolder.current.t(StringKey.Text.everyMomentIsAFreshBeginning),
            AppStringsHolder.current.t(StringKey.Text.progressNotPerfection),
            AppStringsHolder.current.t(StringKey.Text.bePresentInThisMoment),
            AppStringsHolder.current.t(StringKey.Text.youAreCapableOfAmazingThings),
            AppStringsHolder.current.t(StringKey.Text.focusOnWhatMattersMost),
            AppStringsHolder.current.t(StringKey.Text.oneTaskAtATime)
        )
    }
}

enum class MathOperator(val symbol: String, val displaySymbol: String) {
    ADD("+", "+"),
    SUBTRACT("-", "−"),
    MULTIPLY("*", "×"),
    DIVIDE(":", "÷");

    fun apply(a: Int, b: Int): Int = when (this) {
        ADD -> a + b
        SUBTRACT -> a - b
        MULTIPLY -> a * b
        DIVIDE -> if (b != 0) a / b else 0
    }

    companion object {
        fun fromSymbol(raw: String?): MathOperator {
            if (raw.isNullOrBlank()) return ADD
            val s = raw.trim()
            return when (s) {
                "+", "＋" -> ADD
                "-", "−", "–", "—" -> SUBTRACT
                "*", "x", "X", "×", "✕", "·" -> MULTIPLY
                "/", ":", "÷", "／" -> DIVIDE
                else -> ADD
            }
        }

        fun normalize(raw: String?): String = fromSymbol(raw).symbol
    }
}

data class PausePointVariant(
    val label: String = "",
    val text: String = "",
    val seconds: Int = 0,
    val rounds: Int = 0,
    val steps: Int = 0,
    val size: Int = 0,
    val levers: Int = 0,
    val maxOperand: Int = 0,
    val target: Int = 0,
    val mathOperator: String = "+"
) {
    val resolvedMathOperator: MathOperator get() = MathOperator.fromSymbol(mathOperator)
}

data class PausePointConfig(
    val waitingVariants: List<PausePointVariant> = PausePointDefaults.waitingVariants,
    val breathingVariants: List<PausePointVariant> = PausePointDefaults.breathingVariants,
    val walkVariants: List<PausePointVariant> = PausePointDefaults.walkVariants,
    val numberSlideVariants: List<PausePointVariant> = PausePointDefaults.numberSlideVariants,
    val switchVariants: List<PausePointVariant> = PausePointDefaults.switchVariants,
    val mathVariants: List<PausePointVariant> = PausePointDefaults.mathVariants,
    val countingVariants: List<PausePointVariant> = PausePointDefaults.countingVariants,
    val typingVariants: List<PausePointVariant> = PausePointDefaults.typingVariants
) {
    fun variantsFor(type: PausePointTaskType): List<PausePointVariant> = when (type) {
        PausePointTaskType.WAITING -> waitingVariants
        PausePointTaskType.BREATHING -> breathingVariants
        PausePointTaskType.WALK -> walkVariants
        PausePointTaskType.NUMBER_SLIDE -> numberSlideVariants
        PausePointTaskType.SWITCH -> switchVariants
        PausePointTaskType.MATH -> mathVariants
        PausePointTaskType.COUNTING -> countingVariants
        PausePointTaskType.TYPING -> typingVariants
        PausePointTaskType.QR_SCAN -> emptyList()
        PausePointTaskType.NFC_SCAN -> emptyList()
        PausePointTaskType.CHOOSE_APP -> emptyList()
    }
}

object PausePointDefaults {
    val waitingVariants = listOf(PausePointVariant(seconds = 15))
    val breathingVariants = listOf(PausePointVariant(rounds = 3))
    val walkVariants = listOf(PausePointVariant(steps = 10))
    val numberSlideVariants = listOf(PausePointVariant(size = 3))
    val switchVariants = listOf(PausePointVariant(levers = 4))
    val mathVariants = listOf(
        PausePointVariant(maxOperand = 20, mathOperator = "+"),
        PausePointVariant(maxOperand = 20, mathOperator = "-"),
        PausePointVariant(maxOperand = 12, mathOperator = "*"),
        PausePointVariant(maxOperand = 12, mathOperator = ":")
    )
    val countingVariants = listOf(PausePointVariant(target = 15))
    val typingVariants = PausePointTask.sentencePool.map { PausePointVariant(text = it) }

    fun variantsFor(type: PausePointTaskType): List<PausePointVariant> = when (type) {
        PausePointTaskType.WAITING -> waitingVariants
        PausePointTaskType.BREATHING -> breathingVariants
        PausePointTaskType.WALK -> walkVariants
        PausePointTaskType.NUMBER_SLIDE -> numberSlideVariants
        PausePointTaskType.SWITCH -> switchVariants
        PausePointTaskType.MATH -> mathVariants
        PausePointTaskType.COUNTING -> countingVariants
        PausePointTaskType.TYPING -> typingVariants
        PausePointTaskType.QR_SCAN -> emptyList()
        PausePointTaskType.NFC_SCAN -> emptyList()
        PausePointTaskType.CHOOSE_APP -> emptyList()
    }
}

object PausePointEngine {

    fun normalizeNfcId(raw: String): String =
        raw.trim().uppercase().replace(":", "").replace(" ", "").replace("-", "")

    fun hasUsableQrCodes(qrCodes: List<String>): Boolean =
        qrCodes.any { it.trim().isNotEmpty() }

    fun hasUsableNfcTags(nfcTagIds: List<String>): Boolean =
        nfcTagIds.any { normalizeNfcId(it).isNotEmpty() }

    private fun pickVariant(variants: List<PausePointVariant>, fallback: List<PausePointVariant>): PausePointVariant {
        val pool = variants.ifEmpty { fallback }
        return if (pool.isNotEmpty()) pool.random() else PausePointVariant()
    }

    fun isTypeAvailable(
        type: PausePointTaskType,
        qrCodes: List<String> = emptyList(),
        nfcTagIds: List<String> = emptyList(),
        goalPackageNames: Set<String> = emptySet(),
        cameraGranted: Boolean = true,
        nfcAvailable: Boolean = true
    ): Boolean = when (type) {
        PausePointTaskType.QR_SCAN -> hasUsableQrCodes(qrCodes) && cameraGranted
        PausePointTaskType.NFC_SCAN -> hasUsableNfcTags(nfcTagIds) && nfcAvailable
        PausePointTaskType.CHOOSE_APP -> goalPackageNames.isNotEmpty()
        else -> true
    }

    fun availableAlternatives(
        currentType: PausePointTaskType,
        enabledTypes: Set<PausePointTaskType>,
        qrCodes: List<String> = emptyList(),
        nfcTagIds: List<String> = emptyList(),
        goalPackageNames: Set<String> = emptySet(),
        cameraGranted: Boolean = true,
        nfcAvailable: Boolean = true
    ): List<PausePointTaskType> = enabledTypes
        .filter { it != currentType }
        .filter {
            isTypeAvailable(
                type = it,
                qrCodes = qrCodes,
                nfcTagIds = nfcTagIds,
                goalPackageNames = goalPackageNames,
                cameraGranted = cameraGranted,
                nfcAvailable = nfcAvailable
            )
        }

    fun generateTask(
        enabledTypes: Set<PausePointTaskType> = PausePointTaskType.entries.toSet(),
        goalPackageNames: Set<String> = emptySet(),
        goalAppNames: Map<String, String> = emptyMap(),
        qrCodes: List<String> = emptyList(),
        nfcTagIds: List<String> = emptyList(),
        config: PausePointConfig = PausePointConfig(),
        cameraGranted: Boolean = true,
        nfcAvailable: Boolean = true
    ): PausePointTask {
        val filteredTypes = enabledTypes
            .filter { type ->
                when (type) {
                    PausePointTaskType.QR_SCAN -> hasUsableQrCodes(qrCodes) && cameraGranted
                    PausePointTaskType.NFC_SCAN -> hasUsableNfcTags(nfcTagIds) && nfcAvailable
                    PausePointTaskType.CHOOSE_APP -> goalPackageNames.isNotEmpty()
                    else -> true
                }
            }
            .toList()
        if (filteredTypes.isEmpty()) return PausePointTask.Waiting()

        val selectedType = filteredTypes.random()

        return when (selectedType) {
            PausePointTaskType.WAITING -> PausePointTask.Waiting(
                durationSeconds = pickVariant(config.waitingVariants, PausePointDefaults.waitingVariants).seconds.coerceAtLeast(1)
            )
            PausePointTaskType.BREATHING -> PausePointTask.Breathing(
                rounds = pickVariant(config.breathingVariants, PausePointDefaults.breathingVariants).rounds.coerceAtLeast(1)
            )
            PausePointTaskType.WALK -> PausePointTask.Walk(
                steps = pickVariant(config.walkVariants, PausePointDefaults.walkVariants).steps.coerceAtLeast(1)
            )
            PausePointTaskType.QR_SCAN -> PausePointTask.QrScan(
                code = if (qrCodes.isNotEmpty()) qrCodes.random() else "PAUSE-${Random.nextInt(100000, 999999)}",
                validCodes = qrCodes
            )
            PausePointTaskType.NFC_SCAN -> PausePointTask.NfcScan(
                validTagIds = nfcTagIds
            )
            PausePointTaskType.NUMBER_SLIDE -> PausePointTask.NumberSlide(
                size = pickVariant(config.numberSlideVariants, PausePointDefaults.numberSlideVariants).size.coerceAtLeast(3)
            )
            PausePointTaskType.SWITCH -> {
                val v = pickVariant(config.switchVariants, PausePointDefaults.switchVariants)
                PausePointTask.Switch(
                    leverCount = v.levers.coerceAtLeast(2),
                    timeoutSeconds = v.seconds.takeIf { it > 0 }
                )
            }
            PausePointTaskType.MATH -> {
                val v = pickVariant(config.mathVariants, PausePointDefaults.mathVariants)
                PausePointTask.Math(
                    maxOperand = v.maxOperand.coerceAtLeast(1),
                    operator = MathOperator.fromSymbol(v.mathOperator)
                )
            }
            PausePointTaskType.COUNTING -> {
                val v = pickVariant(config.countingVariants, PausePointDefaults.countingVariants)
                PausePointTask.Counting(
                    targetNumber = v.target.coerceAtLeast(1),
                    label = v.label
                )
            }
            PausePointTaskType.TYPING -> {
                val text = pickVariant(config.typingVariants, PausePointDefaults.typingVariants).text
                PausePointTask.Typing(
                    sentence = text.ifBlank { PausePointTask.sentencePool.random() }
                )
            }
            PausePointTaskType.CHOOSE_APP -> {
                if (goalPackageNames.isNotEmpty()) {
                    val randomGoal = goalPackageNames.random()
                    PausePointTask.ChooseApp(
                        suggestedPackage = randomGoal,
                        suggestedAppName = goalAppNames[randomGoal] ?: AppStringsHolder.current.t(StringKey.Text.aProductiveApp)
                    )
                } else {
                    PausePointTask.Waiting()
                }
            }
        }
    }
}
