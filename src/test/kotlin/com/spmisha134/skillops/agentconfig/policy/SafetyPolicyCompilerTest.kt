package com.spmisha134.skillops.agentconfig.policy

import com.spmisha134.skillops.agentconfig.model.AgentKind
import com.spmisha134.skillops.agentconfig.model.ConfigScope
import com.spmisha134.skillops.agentconfig.model.SafetyPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class SafetyPolicyCompilerTest {
    @Test
    fun `exposes path restrictions only for Claude at project scope`() {
        val compiler = SafetyPolicyCompiler()
        assertEquals(listOf(ConfigScope.PROJECT), compiler.supportedScopes(AgentKind.CLAUDE, SafetyPolicy.SENSITIVE_FILES, true))
        assertEquals(emptyList<ConfigScope>(), compiler.supportedScopes(AgentKind.CLAUDE, SafetyPolicy.SENSITIVE_FILES, false))
        assertEquals(emptyList<ConfigScope>(), compiler.supportedScopes(AgentKind.CODEX, SafetyPolicy.SENSITIVE_FILES, true))
        assertEquals(emptyList<ConfigScope>(), compiler.supportedScopes(AgentKind.GEMINI, SafetyPolicy.SENSITIVE_FILES, true))
    }

    @Test
    fun `limits Gemini command rules to user settings`() {
        val compiler = SafetyPolicyCompiler()
        assertEquals(listOf(ConfigScope.USER), compiler.supportedScopes(AgentKind.GEMINI, SafetyPolicy.NO_GIT_PUSH, true))
        assertEquals(listOf(ConfigScope.PROJECT, ConfigScope.USER), compiler.supportedScopes(AgentKind.CODEX, SafetyPolicy.NO_GIT_PUSH, true))
    }
}
