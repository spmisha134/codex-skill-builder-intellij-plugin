package com.spmisha134.skillops.agentconfig.model

enum class EnforcementLevel(val displayName: String) {
    ENFORCED("Enforced"), APPROVAL_REQUIRED("Approval required"), ADVISORY("Advisory"), UNSUPPORTED("Unsupported")
}
