package com.cliuwu.app.ui

object MediaActions {
    fun shareText(title: String, meta: String, id: String): String =
        buildString {
            append(title)
            if (meta.isNotBlank()) {
                append('\n')
                append(meta)
            }
            append("\nID: ")
            append(id)
        }
}
