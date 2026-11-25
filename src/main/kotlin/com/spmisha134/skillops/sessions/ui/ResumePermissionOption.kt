package com.spmisha134.skillops.sessions.ui

data class ResumePermissionOption<T>(
    val mode: T,
    val label: String,
    val description: String,
) {
    override fun toString(): String = label
}
