//
// Created by mrxenginner on 11/05/2025.
//

#ifndef REVC_LOGGER_H
#define REVC_LOGGER_H

#if defined ANDROID

namespace Logger {
    // Opens log.txt in the game folder (or a fallback folder), sends stdout
    // and stderr to it and starts the free time watchdog.
    void Init();

    // Writes one line with a time stamp to log.txt and to logcat.
    void Log(const char* fmt, ...);

    // Writes one line to crash_log.txt, log.txt and logcat.
    void CrashLog(const char* fmt, ...);

    // Records what the game does now. Repeats of the same step are dropped,
    // so it is cheap to call from the main loop. The watchdog uses it to tell
    // if the game stopped moving.
    void SetStage(const char* fmt, ...);

    // Writes one line to crash_log.txt with write(). It takes no lock and
    // uses no buffer, so the signal handler can call it during a crash.
    void RawLine(const char* text);

    // Path of log.txt, or "" when no file is open.
    const char* FilePath();
}
#endif

#endif
