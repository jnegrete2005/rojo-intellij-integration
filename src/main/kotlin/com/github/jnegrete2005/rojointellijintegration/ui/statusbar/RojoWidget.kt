package com.github.jnegrete2005.rojointellijintegration.ui.statusbar

/**
 * Small state holder for the Rojo status bar UI.
 *
 * The factory will use this class later to map Rojo's runtime state into the
 * text/tooltip shown in the IDE status bar.
 */
class RojoWidget {

    /**
     * Compact state representation used by the status bar.
     *
     * We keep it intentionally small for now so the widget/factory split stays
     * easy to understand while the UI is still being built step by step.
     */
    data class State(
        val installed: Boolean = false,
        val running: Boolean = false,
        val message: String = "Rojo"
    ) {
        fun toStatusText(): String = buildString {
            append(message)
            append(" | installed=")
            append(installed)
            append(" | running=")
            append(running)
        }
    }

    private var state: State = State()

    /** Returns the current state snapshot. */
    fun getState(): State = state

    /** Updates the current state snapshot. */
    fun setState(newState: State) {
        state = newState
    }

    /** Convenience helper for the most common update. */
    fun setRuntimeStatus(installed: Boolean, running: Boolean, message: String = "Rojo") {
        state = State(installed = installed, running = running, message = message)
    }

    /** Text that the future factory will show in the status bar. */
    fun getStatusText(): String = state.toStatusText()
}
