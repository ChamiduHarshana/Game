// IAdbShellService.aidl
// On-demand Shizuku-style Binder IPC contract for xCHAMi GameSpace.
// Only bound while the user actively executes safe optimization commands, then released.
package com.example.adb;

interface IAdbShellService {
    /** Ping the bound worker to confirm liveness. Returns true when responsive. */
    boolean ping();

    /** Returns the effective Linux UID (2000 = shell / ADB, 0 = root, >10000 = app sandbox). */
    int getUid();

    /**
     * Executes a pre-validated, allowlisted shell command.
     * Implementations MUST verify commands against AdbSafetyGuard before execution.
     * Returns stdout + stderr combined, or a structured "[BLOCKED]" / "[ERROR]" prefix.
     */
    String execCommand(String command);

    /** Tears down the on-demand worker process so zero RAM/battery is held in the background. */
    oneway void destroy();
}
