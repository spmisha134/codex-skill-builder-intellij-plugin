package com.spmisha134.skillops.sessions.terminal

internal object ShellArguments {
    fun quote(value: String): String = "'${value.replace("'", "'\\''")}'"
}
