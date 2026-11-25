package com.spmisha134.skillops.actions

import com.spmisha134.skillops.memory.model.MemoryProvider

class ShowClaudeMemoryAction : ShowCodexMemoryAction(initialProvider = MemoryProvider.CLAUDE)
