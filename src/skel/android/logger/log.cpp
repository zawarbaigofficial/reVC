//
// Created by mrxenginner on 11/05/2025.
//

#if defined ANDROID

#include "common.h"
#include "log.h"
#include "AndroidMain.h"

#include <android/log.h>
#include <pthread.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <time.h>
#include <unistd.h>

namespace {

const size_t kPathSize = 1024;
const size_t kLineSize = 2048;
const size_t kStageSize = 256;

// Start a new file when the old one is bigger than this.
const long kMaxLogSize = 512 * 1024;

char g_logPath[kPathSize];
FILE* g_logFile = nullptr;
FILE* g_crashFile = nullptr;
pthread_mutex_t g_lock = PTHREAD_MUTEX_INITIALIZER;
bool g_initTried = false;
bool g_watchdogStarted = false;

char g_stage[kStageSize] = "nothing yet";
time_t g_stageTime = 0;
time_t g_warnTime = 0;

void Stamp(char* out, size_t size)
{
    time_t now = time(nullptr);
    struct tm tmv;
    localtime_r(&now, &tmv);
    snprintf(out, size, "%02d:%02d:%02d", tmv.tm_hour, tmv.tm_min, tmv.tm_sec);
}

void WriteLine(FILE* file, const char* tag, const char* message)
{
    if (file == nullptr)
        return;

    char stamp[16];
    Stamp(stamp, sizeof(stamp));
    fprintf(file, "[%s] %s%s%s\n", stamp, tag,
            (tag != nullptr && tag[0] != '\0') ? " " : "", message);
    fflush(file);
}

void CutNewlines(char* text)
{
    size_t len = strlen(text);
    while (len > 0 && (text[len - 1] == '\n' || text[len - 1] == '\r'))
        text[--len] = '\0';
}

// Opens "<dir>/<name>". Returns nil and leaves outPath alone on failure.
FILE* OpenUnder(const char* dir, const char* name, const char* mode, char* outPath)
{
    if (dir == nullptr || dir[0] == '\0')
        return nullptr;

    char path[kPathSize];
    snprintf(path, sizeof(path), "%s/%s", dir, name);
    FILE* file = fopen(path, mode);
    if (file != nullptr) {
        strncpy(outPath, path, kPathSize - 1);
        outPath[kPathSize - 1] = '\0';
    }
    return file;
}

// The log lives next to the game data. If that does not work, use the app
// folder, then the storage root.
const char* const kFallbackDirs[] = {
        "/storage/emulated/0",
        "/data/local/tmp",
};

void* WatchdogThread(void*)
{
    for (;;) {
        sleep(5);

        pthread_mutex_lock(&g_lock);
        if (g_logFile != nullptr && g_stageTime != 0) {
            time_t now = time(nullptr);
            long quiet = (long)(now - g_stageTime);
            if (quiet >= 30 && (g_warnTime == 0 || now - g_warnTime >= 30)) {
                char stage[kStageSize];
                strncpy(stage, g_stage, sizeof(stage) - 1);
                stage[sizeof(stage) - 1] = '\0';

                char line[kLineSize];
                snprintf(line, sizeof(line),
                         "no step change for %ld s. Last step: %s", quiet, stage);
                WriteLine(g_logFile, "WATCHDOG", line);
                __android_log_print(ANDROID_LOG_WARN, "reVC", "%s", line);
                g_warnTime = now;
            }
        }
        pthread_mutex_unlock(&g_lock);
    }
    return nullptr;
}

void WriteHeader()
{
    time_t now = time(nullptr);
    struct tm tmv;
    localtime_r(&now, &tmv);

    char date[64];
    strftime(date, sizeof(date), "%Y-%m-%d %H:%M:%S", &tmv);

    const char* root = getenv("STORAGE_ROOT");
    const char* appDir = getenv("LOG_DIR");

    char line[kLineSize];
    WriteLine(g_logFile, "", "==============================================");
    snprintf(line, sizeof(line), "reVC start: %s", date);
    WriteLine(g_logFile, "", line);
    snprintf(line, sizeof(line), "Build: %s %s", __DATE__, __TIME__);
    WriteLine(g_logFile, "", line);
    snprintf(line, sizeof(line), "Storage root: %s", (root && root[0]) ? root : "(not set)");
    WriteLine(g_logFile, "", line);
    snprintf(line, sizeof(line), "App folder: %s", (appDir && appDir[0]) ? appDir : "(not set)");
    WriteLine(g_logFile, "", line);
    snprintf(line, sizeof(line), "Log file: %s", g_logPath);
    WriteLine(g_logFile, "", line);
}

} // namespace

namespace Logger {

void Init()
{
    pthread_mutex_lock(&g_lock);

    if (g_logFile != nullptr) {
        pthread_mutex_unlock(&g_lock);
        return;
    }

    // Try the game folder first, so the file is easy to find and to send.
    const char* dirs[4];
    dirs[0] = getenv("STORAGE_ROOT");
    dirs[1] = getenv("LOG_DIR");
    dirs[2] = kFallbackDirs[0];
    dirs[3] = kFallbackDirs[1];

    char path[kPathSize];
    for (int i = 0; i < 4 && g_logFile == nullptr; i++) {
        const char* dir = dirs[i];
        if (dir == nullptr || dir[0] == '\0')
            continue;

        snprintf(path, sizeof(path), "%s/log.txt", dir);
        struct stat info;
        if (stat(path, &info) == 0 && info.st_size > kMaxLogSize) {
            FILE* drop = fopen(path, "w");
            if (drop != nullptr)
                fclose(drop);
        }

        FILE* file = fopen(path, "a");
        if (file != nullptr) {
            g_logFile = file;
            strncpy(g_logPath, path, kPathSize - 1);
            g_logPath[kPathSize - 1] = '\0';
        }
    }

    if (g_logFile != nullptr) {
        WriteHeader();
        g_stageTime = time(nullptr);
        g_warnTime = 0;
    }

    g_initTried = true;

    if (g_logFile != nullptr && !g_watchdogStarted) {
        pthread_t thread;
        if (pthread_create(&thread, nullptr, WatchdogThread, nullptr) == 0) {
            pthread_detach(thread);
            g_watchdogStarted = true;
        }
    }

    pthread_mutex_unlock(&g_lock);

    if (g_logFile == nullptr)
        return;

    // The game prints with printf. Send that text to the same file, so a hang
    // still leaves a report on the phone.
    fflush(stdout);
    fflush(stderr);
    if (freopen(g_logPath, "a", stdout) != nullptr)
        setvbuf(stdout, nullptr, _IOLBF, 0);
    if (freopen(g_logPath, "a", stderr) != nullptr)
        setvbuf(stderr, nullptr, _IONBF, 0);
}

void Log(const char* fmt, ...)
{
    char message[kLineSize];

    va_list arg;
    va_start(arg, fmt);
    vsnprintf(message, sizeof(message), fmt, arg);
    va_end(arg);
    CutNewlines(message);

    __android_log_write(ANDROID_LOG_INFO, "reVC", message);

    if (g_logFile == nullptr && !g_initTried)
        Init();

    pthread_mutex_lock(&g_lock);
    WriteLine(g_logFile, "", message);
    pthread_mutex_unlock(&g_lock);
}

void CrashLog(const char* fmt, ...)
{
    char message[kLineSize];

    va_list arg;
    va_start(arg, fmt);
    vsnprintf(message, sizeof(message), fmt, arg);
    va_end(arg);
    CutNewlines(message);

    __android_log_write(ANDROID_LOG_FATAL, "reVC", message);

    if (g_logFile == nullptr && !g_initTried)
        Init();

    pthread_mutex_lock(&g_lock);

    if (g_crashFile == nullptr) {
        const char* root = getenv("STORAGE_ROOT");
        const char* appDir = getenv("LOG_DIR");
        char crashPath[kPathSize];
        if (root != nullptr && root[0] != '\0')
            g_crashFile = OpenUnder(root, "crash_log.txt", "w", crashPath);
        if (g_crashFile == nullptr && appDir != nullptr && appDir[0] != '\0')
            g_crashFile = OpenUnder(appDir, "crash_log.txt", "w", crashPath);
        if (g_crashFile == nullptr)
            g_crashFile = OpenUnder(kFallbackDirs[0], "crash_log.txt", "w", crashPath);
    }

    WriteLine(g_crashFile, "", message);
    WriteLine(g_logFile, "CRASH", message);

    pthread_mutex_unlock(&g_lock);
}

void SetStage(const char* fmt, ...)
{
    char message[kStageSize];

    va_list arg;
    va_start(arg, fmt);
    vsnprintf(message, sizeof(message), fmt, arg);
    va_end(arg);
    CutNewlines(message);

    pthread_mutex_lock(&g_lock);

    g_stageTime = time(nullptr);

    if (strcmp(message, g_stage) != 0) {
        strncpy(g_stage, message, kStageSize - 1);
        g_stage[kStageSize - 1] = '\0';
        g_warnTime = 0;

        char line[kLineSize];
        snprintf(line, sizeof(line), "STEP: %s", message);
        WriteLine(g_logFile, "", line);
    }

    pthread_mutex_unlock(&g_lock);
}

const char* FilePath()
{
    return g_logPath;
}

} // namespace Logger

#endif
