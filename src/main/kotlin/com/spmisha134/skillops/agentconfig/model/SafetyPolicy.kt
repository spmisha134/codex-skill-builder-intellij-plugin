package com.spmisha134.skillops.agentconfig.model

enum class SafetyPolicy(val title: String, val needsPath: Boolean = false, val needsCommand: Boolean = false) {
    NO_GIT_PUSH("No Git Push"),
    NO_DESTRUCTIVE_GIT("No Destructive Git"),
    PROTECTED_FILES("Protected Files", needsPath = true),
    PROTECTED_DIRECTORIES("Protected Directories", needsPath = true),
    SENSITIVE_FILES("Sensitive Files", needsPath = true),
    CUSTOM_RESTRICTION("Custom Restriction", needsCommand = true),
}
