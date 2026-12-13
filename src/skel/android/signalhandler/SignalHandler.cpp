//
// Created by mrxenginner on 11/05/2025.
//

#if defined ANDROID

#include "SignalHandler.h"
#include "../logger/log.h"

#include <csignal>
#include <dlfcn.h>
#include <stdarg.h>
#include <unwind.h>
#include <stdio.h>
#include <string.h>
#include <time.h>
#include <ucontext.h>
#include <unistd.h>

extern uintptr_t g_libREVC;

namespace CrashHandler {
    static struct sigaction oldHandlers[4]; // 0: SEGV, 1: ABRT, 2: FPE, 3: BUS
    static char altStack[64 * 1024];

    // One line to crash_log.txt. Uses a stack buffer and write() only, so it
    // works when the app is failing and no other thread can help.
    static void Raw(const char* fmt, ...)
    {
        char line[512];
        va_list arg;
        va_start(arg, fmt);
        vsnprintf(line, sizeof(line), fmt, arg);
        va_end(arg);
        Logger::RawLine(line);
    }

    static int frameCount = 0;

    static _Unwind_Reason_Code TraceFrame(_Unwind_Context* context, void* arg)
    {
        uintptr_t pc = (uintptr_t)_Unwind_GetIP(context);
        if (pc == 0)
            return _URC_NO_REASON;

        Dl_info info;
        if (dladdr((void*)pc, &info) != 0 && info.dli_sname != nullptr)
            Raw("  %d: +0x%lx %s", frameCount, (unsigned long)(pc - g_libREVC), info.dli_sname);
        else
            Raw("  %d: +0x%lx", frameCount, (unsigned long)(pc - g_libREVC));

        return ++frameCount >= 30 ? _URC_END_OF_STACK : _URC_NO_REASON;
    }

    static void PrintBacktrace()
    {
        frameCount = 0;
        Raw("Backtrace. Addresses are offsets in librevc.so.");
        _Unwind_Backtrace(TraceFrame, nullptr);
    }

    void SignalHandler(int signum, siginfo_t* info, void* contextPtr) {
        auto* context = static_cast<ucontext_t*>(contextPtr);

        const char* signalName = nullptr;
        switch (signum) {
            case SIGSEGV: signalName = "SIGSEGV"; break;
            case SIGABRT: signalName = "SIGABRT"; break;
            case SIGFPE:  signalName = "SIGFPE";  break;
            case SIGBUS:  signalName = "SIGBUS";  break;
            default:      signalName = "unknown"; break;
        }

        Raw(" ");
        Raw("Crash: %s. Fault address: %p", signalName, info ? info->si_addr : nullptr);

#if defined(__arm__)
        Raw("pc: +0x%lx lr: +0x%lx",
            (unsigned long)(context->uc_mcontext.arm_pc - g_libREVC),
            (unsigned long)(context->uc_mcontext.arm_lr - g_libREVC));
#else
        Raw("pc: +0x%lx lr: +0x%lx",
            (unsigned long)(context->uc_mcontext.pc - g_libREVC),
            (unsigned long)(context->uc_mcontext.regs[30] - g_libREVC));
#endif

        PrintBacktrace();

        // The app must not go back to the bad code: the report is on disk now.
        _exit(1);
    }

    void SetupSignalHandlers() {
        // A stack overflow leaves no room on the normal stack for this handler.
        stack_t stack {};
        stack.ss_sp = altStack;
        stack.ss_size = sizeof(altStack);
        sigaltstack(&stack, nullptr);

        struct {
            int signal;
            int index;
        } signals[] = {
                { SIGSEGV, 0 },
                { SIGABRT, 1 },
                { SIGFPE,  2 },
                { SIGBUS,  3 },
        };

        for (const auto& s : signals) {
            struct sigaction act {};
            act.sa_sigaction = SignalHandler;
            sigemptyset(&act.sa_mask);
            act.sa_flags = SA_SIGINFO | SA_ONSTACK;
            sigaction(s.signal, &act, &oldHandlers[s.index]);
        }
    }
}
#endif
