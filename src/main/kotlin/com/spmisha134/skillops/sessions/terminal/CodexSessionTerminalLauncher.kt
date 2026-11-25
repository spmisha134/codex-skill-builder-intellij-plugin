package com.spmisha134.skillops.sessions.terminal

import com.intellij.openapi.project.Project
import com.intellij.terminal.ui.TerminalWidget
import com.spmisha134.skillops.sessions.model.CodexResumePermissionMode
import com.spmisha134.skillops.sessions.model.SessionResumeTarget
import org.jetbrains.plugins.terminal.TerminalToolWindowManager
import java.nio.file.Files
import java.nio.file.Path

class CodexSessionTerminalLauncher {
    fun launchNew(project: Project, projectRoot: Path, command: String) {
        val terminalManager = TerminalToolWindowManager.getInstance(project)
        val widget = terminalManager.createCompatibleShellWidget(
            workingDirectory = projectRoot.toAbsolutePath().normalize().toString(),
            tabName = "Codex: New Session",
        )
        terminalManager.toolWindow.activate {
            widget.requestFocus()
            widget.sendCommandToExecute(command)
        }
    }

    fun resume(
        project: Project,
        target: SessionResumeTarget,
        projectRoot: Path,
        permissionMode: CodexResumePermissionMode = CodexResumePermissionMode.RESTORE_SESSION,
    ) {
        val workingDirectory = target.workingDirectory
            ?.takeIf(Files::isDirectory)
            ?: projectRoot.toAbsolutePath().normalize()
        val shortId = target.sessionId.take(8)
        val terminalManager = TerminalToolWindowManager.getInstance(project)
        val widget = terminalManager.createCompatibleShellWidget(
            workingDirectory = workingDirectory.toString(),
            tabName = "Codex: $shortId",
        )
        terminalManager.toolWindow.activate {
            widget.requestFocus()
            widget.sendCommandToExecute(
                CodexResumeCommand.build(target.sessionId, target.modelName, permissionMode),
            )
        }
    }

    fun fork(
        project: Project,
        target: SessionResumeTarget,
        targetProjectRoot: Path,
        permissionMode: CodexResumePermissionMode = CodexResumePermissionMode.RESTORE_SESSION,
    ) {
        val normalizedTargetRoot = targetProjectRoot.toAbsolutePath().normalize()
        val shortId = target.sessionId.take(8)
        val terminalManager = TerminalToolWindowManager.getInstance(project)
        val widget = terminalManager.createCompatibleShellWidget(
            workingDirectory = normalizedTargetRoot.toString(),
            tabName = "Codex Fork: $shortId",
        )
        terminalManager.toolWindow.activate {
            widget.requestFocus()
            widget.sendCommandToExecute(
                CodexForkCommand.build(
                    target.sessionId,
                    normalizedTargetRoot,
                    target.modelName,
                    permissionMode,
                ),
            )
        }
    }

    private fun TerminalToolWindowManager.createCompatibleShellWidget(
        workingDirectory: String,
        tabName: String,
    ): TerminalWidget {
        val modernMethod = javaClass.methods.firstOrNull { method ->
            method.name == "createNewSession" &&
                method.parameterTypes.contentEquals(
                    arrayOf(
                        String::class.java,
                        String::class.java,
                        List::class.java,
                        Boolean::class.javaPrimitiveType,
                        Boolean::class.javaPrimitiveType,
                    ),
                )
        }
        val method = modernMethod ?: javaClass.getMethod(
            "createShellWidget",
            String::class.java,
            String::class.java,
            Boolean::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType,
        )
        val arguments = if (modernMethod != null) {
            arrayOf<Any?>(workingDirectory, tabName, null, true, true)
        } else {
            arrayOf<Any?>(workingDirectory, tabName, true, true)
        }
        return method.invoke(this, *arguments) as TerminalWidget
    }
}
