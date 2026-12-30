package com.cliuwu.app.player

sealed interface EndFileOutcome {
    data object Eof : EndFileOutcome
    data class Error(val message: String?) : EndFileOutcome
    data object Other : EndFileOutcome
}

object MpvEventParser {
    fun endFile(reason: String?, fileError: String?): EndFileOutcome = when (reason) {
        "eof" -> EndFileOutcome.Eof
        "error" -> EndFileOutcome.Error(
            fileError
                ?.replace(Regex("[\\r\\n]+"), " ")
                ?.trim()
                ?.takeIf { it.isNotEmpty() },
        )
        else -> EndFileOutcome.Other
    }
}
