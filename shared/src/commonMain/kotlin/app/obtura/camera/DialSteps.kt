package app.obtura.camera

/** One step to set the shutter. The app turns each kind into a sentence; [mark] is the dial figure. */
data class Step(val kind: StepKind, val mark: String = "")

enum class StepKind {
    /** Check that the front (slow) dial is on its rest mark. */
    FRONT_ON_REST,
    /** Turn the winding knob to the stop. Always before you change the speed. */
    WIND,
    /** Lift the top dial, turn it to the mark, let it drop into place. */
    TOP_TO,
    /** Press the catch with a thumbnail and turn the front dial to the mark. */
    FRONT_TO,
    /** Use a tripod or a firm support. */
    SUPPORT,
    /** After the photo, put the front dial back on its rest mark. */
    FRONT_BACK,
    /** One-dial cameras: turn the speed dial to the mark. */
    SET_SPEED,
}

object DialSteps {
    /** The steps to set [speed] on [body], from the Leitz instructions ("Setting shutter speeds - Summary"). */
    fun forSpeed(body: Body, speed: Speed, handHeldSeconds: Double): List<Step> = when {
        !body.twoDials -> listOf(Step(StepKind.WIND), Step(StepKind.SET_SPEED, speed.mark)) +
            if (speed.seconds > handHeldSeconds * 1.01) listOf(Step(StepKind.SUPPORT)) else emptyList()
        speed.dial == Dial.FAST -> listOf(
            Step(StepKind.FRONT_ON_REST, body.slowRest),
            Step(StepKind.WIND),
            Step(StepKind.TOP_TO, speed.mark),
        ) + if (speed.seconds > handHeldSeconds * 1.01) listOf(Step(StepKind.SUPPORT)) else emptyList()
        else -> listOf(
            Step(StepKind.WIND),
            Step(StepKind.TOP_TO, body.slowIndex),
            Step(StepKind.FRONT_TO, speed.mark),
            Step(StepKind.SUPPORT),
            Step(StepKind.FRONT_BACK, body.slowRest),
        )
    }
}
