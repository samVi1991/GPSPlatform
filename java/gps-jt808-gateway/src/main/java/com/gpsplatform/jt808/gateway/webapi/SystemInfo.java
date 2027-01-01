package com.gpsplatform.jt808.gateway.webapi;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/** 进程的内存（MB）与 CPU 时间。 */
@JsonPropertyOrder({"ProcessId", "WorkingSet64", "PeakWorkingSet64", "PrivateMemorySize64", "CPUTotalProcessorTime"})
record SystemInfo(@JsonProperty("ProcessId") long processId,
        @JsonProperty("WorkingSet64") double workingSet,
        @JsonProperty("PeakWorkingSet64") double peakWorkingSet,
        @JsonProperty("PrivateMemorySize64") double privateMemory,
        @JsonProperty("CPUTotalProcessorTime") String cpuTime) {

    private static final Path PROC_STATUS = Path.of("/proc/self/status");

    static SystemInfo collect() {
        ProcessHandle process = ProcessHandle.current();
        String cpuTime = formatTimeSpan(process.info().totalCpuDuration().orElse(Duration.ZERO));
        Map<String, Double> memory = readProcStatus();
        if (memory.containsKey("VmRSS")) {
            return new SystemInfo(process.pid(), memory.get("VmRSS"), memory.getOrDefault("VmHWM", 0.0),
                    memory.getOrDefault("VmData", 0.0), cpuTime);
        }
        // 没有 /proc 的系统上取不到常驻内存，用 JVM 已提交的内存代替。
        var beans = ManagementFactory.getMemoryMXBean();
        double committed = (beans.getHeapMemoryUsage().getCommitted() + beans.getNonHeapMemoryUsage().getCommitted())
                / 1024.0 / 1024.0;
        return new SystemInfo(process.pid(), committed, committed, committed, cpuTime);
    }

    private static Map<String, Double> readProcStatus() {
        Map<String, Double> values = new HashMap<>();
        try {
            for (String line : Files.readAllLines(PROC_STATUS)) {
                if (line.endsWith(" kB")) {
                    int colon = line.indexOf(':');
                    values.put(line.substring(0, colon),
                            Long.parseLong(line.substring(colon + 1, line.length() - 3).trim()) / 1024.0);
                }
            }
        } catch (IOException e) {
            return Map.of();
        }
        return values;
    }

    /** .NET TimeSpan 的默认格式：[d.]hh:mm:ss[.fffffff]。 */
    static String formatTimeSpan(Duration duration) {
        StringBuilder text = new StringBuilder();
        if (duration.toDays() > 0) {
            text.append(duration.toDays()).append('.');
        }
        text.append("%02d:%02d:%02d".formatted(duration.toHoursPart(), duration.toMinutesPart(), duration.toSecondsPart()));
        int ticks = duration.toNanosPart() / 100;
        if (ticks > 0) {
            text.append(".%07d".formatted(ticks));
        }
        return text.toString();
    }
}
