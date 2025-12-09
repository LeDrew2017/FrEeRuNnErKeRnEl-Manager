package com.freerunner.kernelmanager.models;

public enum ProfileCapabilities {
    CAP_CHOWN(0, "CHOWN", "Make arbitrary changes to file UIDs and GIDs"),
    CAP_DAC_OVERRIDE(1, "DAC_OVERRIDE", "Bypass file read, write, and execute permission checks"),
    CAP_DAC_READ_SEARCH(2, "DAC_READ_SEARCH", "Bypass file read permission checks and directory read/execute checks"),
    CAP_FOWNER(3, "FOWNER", "Bypass permission checks on operations that normally require the filesystem UID of the process to match the UID of the file"),
    CAP_FSETID(4, "FSETID", "Don’t clear set-user-ID and set-group-ID permission bits when a file is modified"),
    CAP_KILL(5, "KILL", "Bypass permission checks for sending signals"),
    CAP_SETGID(6, "SETGID", "Make arbitrary manipulations of process GIDs"),
    CAP_SETUID(7, "SETUID", "Make arbitrary manipulations of process UIDs"),
    CAP_SETPCAP(8, "SETPCAP", "Grant or remove any capability in the caller’s permitted capability set"),
    CAP_LINUX_IMMUTABLE(9, "LINUX_IMMUTABLE", "Set the FS_APPEND_FL and FS_IMMUTABLE_FL inode flags"),
    CAP_NET_BIND_SERVICE(10, "NET_BIND_SERVICE", "Bind a socket to Internet domain"),
    CAP_NET_BROADCAST(11, "NET_BROADCAST", "Make socket broadcasts, and listen to multicasts"),
    CAP_NET_ADMIN(12, "NET_ADMIN", "Perform various network-related operations"),
    CAP_NET_RAW(13, "NET_RAW", "Use RAW and PACKET sockets"),
    CAP_IPC_LOCK(14, "IPC_LOCK", "Lock memory"),
    CAP_IPC_OWNER(15, "IPC_OWNER", "Bypass permission checks for operations on System V IPC objects"),
    CAP_SYS_MODULE(16, "SYS_MODULE", "Load and unload kernel modules"),
    CAP_SYS_RAWIO(17, "SYS_RAWIO", "Perform I/O port operations"),
    CAP_SYS_CHROOT(18, "SYS_CHROOT", "Use chroot(2)"),
    CAP_SYS_PTRACE(19, "SYS_PTRACE", "Trace arbitrary processes using ptrace(2)"),
    CAP_SYS_PACCT(20, "SYS_PACCT", "Use acct(2)"),
    CAP_SYS_ADMIN(21, "SYS_ADMIN", "Perform a range of system administration operations"),
    CAP_SYS_BOOT(22, "SYS_BOOT", "Use reboot(2) and kexec_load(2)"),
    CAP_SYS_NICE(23, "SYS_NICE", "Raise process nice value"),
    CAP_SYS_RESOURCE(24, "SYS_RESOURCE", "Override resource Limits"),
    CAP_SYS_TIME(25, "SYS_TIME", "Set system clock"),
    CAP_SYS_TTY_CONFIG(26, "SYS_TTY_CONFIG", "Use vhangup(2)"),
    CAP_MKNOD(27, "MKNOD", "Create special files using mknod(2)"),
    CAP_LEASE(28, "LEASE", "Establish leases on arbitrary files"),
    CAP_AUDIT_WRITE(29, "AUDIT_WRITE", "Write records to kernel auditing log"),
    CAP_AUDIT_CONTROL(30, "AUDIT_CONTROL", "Enable and disable kernel auditing"),
    CAP_SETFCAP(31, "SETFCAP", "Grant or remove any capability in any capability set to any file"),
    CAP_MAC_OVERRIDE(32, "MAC_OVERRIDE", "Override Mandatory Access Control (MAC)"),
    CAP_MAC_ADMIN(33, "MAC_ADMIN", "Allow MAC configuration or state changes"),
    CAP_SYSLOG(34, "SYSLOG", "Perform privileged syslog(2) operations"),
    CAP_WAKE_ALARM(35, "WAKE_ALARM", "Trigger something that will wake up the system"),
    CAP_BLOCK_SUSPEND(36, "BLOCK_SUSPEND", "Employ features that can block system suspend"),
    CAP_AUDIT_READ(37, "AUDIT_READ", "Allow reading the audit log"),
    CAP_PERFMON(38, "PERFMON", "Allow performance monitoring"),
    CAP_BPF(39, "BPF", "Allow BPF operations"),
    CAP_CHECKPOINT_RESTORE(40, "CHECKPOINT_RESTORE", "Allow processes to be checkpointed");

    private final int cap;
    private final String display;
    private final String desc;

    ProfileCapabilities(int cap, String display, String desc) {
        this.cap = cap;
        this.display = display;
        this.desc = desc;
    }

    public int getCap() { return cap; }
    public String getDisplay() { return display; }
    public String getDesc() { return desc; }

    public static ProfileCapabilities fromCap(int cap) {
        for (ProfileCapabilities c : values()) {
            if (c.cap == cap) return c;
        }
        return null;
    }
}
