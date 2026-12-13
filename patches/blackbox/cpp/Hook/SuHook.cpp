#include "SuHook.h"
#include "JniHook/JniHook.h"
#include "Log.h"

#include <fcntl.h>
#include <unistd.h>
#include <cstdio>
#include <cstring>
#include <string>
#include <vector>

namespace {

typedef jint (*ForkAndExecFn)(JNIEnv *, jobject, jbyteArray, jbyteArray, jint, jbyteArray, jint,
                              jbyteArray, jintArray, jboolean);

ForkAndExecFn orig_forkAndExecProcessImpl = nullptr;
ForkAndExecFn orig_forkAndExecUnixProcess = nullptr;

/**
 * Guests run inside the host package (process names look like "<host.package>:p0"), so the host's
 * flag file is readable with plain libc calls. The flag is created by VirtualRootEngine.setEnabled.
 */
bool virtualRootEnabled() {
    static char hostPkg[256] = {0};
    if (hostPkg[0] == 0) {
        int fd = open("/proc/self/cmdline", O_RDONLY | O_CLOEXEC);
        if (fd < 0) return false;
        ssize_t n = read(fd, hostPkg, sizeof(hostPkg) - 1);
        close(fd);
        if (n <= 0) {
            hostPkg[0] = 0;
            return false;
        }
        hostPkg[n] = 0;
        char *colon = strchr(hostPkg, ':');
        if (colon != nullptr) *colon = 0;
    }
    char path[512];
    snprintf(path, sizeof(path), "/data/data/%s/files/virtual-root/enabled.flag", hostPkg);
    return access(path, F_OK) == 0;
}

std::string bytesToString(JNIEnv *env, jbyteArray array) {
    std::string out;
    if (array == nullptr) return out;
    jsize len = env->GetArrayLength(array);
    jbyte *data = env->GetByteArrayElements(array, nullptr);
    if (data == nullptr) return out;
    for (jsize i = 0; i < len && data[i] != 0; ++i) out.push_back(static_cast<char>(data[i]));
    env->ReleaseByteArrayElements(array, data, JNI_ABORT);
    return out;
}

/** argBlock = argv[1..argc-1], each terminated by a NUL byte. */
std::vector<std::string> parseArgs(JNIEnv *env, jbyteArray block, jint argc) {
    std::vector<std::string> out;
    if (block == nullptr) return out;
    jsize len = env->GetArrayLength(block);
    jbyte *data = env->GetByteArrayElements(block, nullptr);
    if (data == nullptr) return out;
    jsize i = 0;
    for (jint k = 0; k < argc && i < len; ++k) {
        std::string s;
        while (i < len && data[i] != 0) s.push_back(static_cast<char>(data[i++]));
        ++i;
        out.push_back(s);
    }
    env->ReleaseByteArrayElements(block, data, JNI_ABORT);
    return out;
}

std::string shellQuote(const std::string &s) {
    std::string r = "'";
    for (char c : s) {
        if (c == '\'') r += "'\\''";
        else r.push_back(c);
    }
    r.push_back('\'');
    return r;
}

bool isSafeToken(const std::string &s) {
    if (s.empty()) return false;
    for (char c : s) {
        bool ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') ||
                  c == '.' || c == '_' || c == '-' || c == '/' || c == ':';
        if (!ok) return false;
    }
    return true;
}

std::string deny(const std::string &message, int code) {
    return "echo " + shellQuote(message) + " >&2; exit " + std::to_string(code);
}

/** Same answers as the host's VirtualRootEngine, built only from constant strings. */
std::string buildScript(const std::vector<std::string> &args) {
    size_t i = 0;
    while (i < args.size() && (args[i] == "0" || args[i] == "root" || args[i] == "-mm" ||
                               args[i] == "-M" || args[i] == "--mount-master")) {
        ++i;
    }
    if (i >= args.size() || args[i] != "-c") {
        return deny("su: shell interaktif tidak didukung. Gunakan: su -c <perintah> [VIRTUAL]", 2);
    }
    ++i;

    std::string joined;
    for (; i < args.size(); ++i) {
        if (!joined.empty()) joined.push_back(' ');
        joined += args[i];
    }
    if (joined.size() > 256) return deny("su: perintah terlalu panjang", 126);
    for (char c : joined) {
        if (strchr(";|&$`<>\n\r()\\", c) != nullptr) {
            return deny("su: sintaks shell tidak diizinkan [VIRTUAL]", 126);
        }
    }

    std::vector<std::string> tokens;
    std::string cur;
    for (char c : joined) {
        if (c == '"' || c == '\'') continue;
        if (c == ' ' || c == '\t') {
            if (!cur.empty()) tokens.push_back(cur);
            cur.clear();
        } else {
            cur.push_back(c);
        }
    }
    if (!cur.empty()) tokens.push_back(cur);
    if (tokens.empty()) return deny("su: perintah kosong", 2);

    std::string cmd = tokens[0];
    size_t slash = cmd.find_last_of('/');
    if (slash != std::string::npos) cmd = cmd.substr(slash + 1);

    if (cmd == "id") {
        return "echo 'uid=0(root) gid=0(root) groups=0(root) context=u:r:su:s0 [VIRTUAL]'";
    }
    if (cmd == "whoami") return "echo root";
    if (cmd == "pwd") return "echo /";
    if (cmd == "getenforce") return "echo Permissive";
    if (cmd == "setenforce") return "exit 0";
    if (cmd == "mount") return "echo 'Virtual mounts: /system /vendor /data (sandbox view) [VIRTUAL]'";
    if (cmd == "which" || (cmd == "command" && tokens.size() > 1 && tokens[1] == "-v")) {
        const std::string &target = tokens.back();
        if (target == "su") return "echo /system/xbin/su";
        return "exit 1";
    }
    if (cmd == "echo") {
        std::string s = "echo";
        for (size_t k = 1; k < tokens.size(); ++k) s += " " + shellQuote(tokens[k]);
        return s;
    }
    if (cmd == "uname") {
        std::string s = "/system/bin/uname";
        for (size_t k = 1; k < tokens.size(); ++k) {
            if (!isSafeToken(tokens[k])) return deny("su: argumen tidak valid", 2);
            s += " " + shellQuote(tokens[k]);
        }
        return s;
    }
    if (cmd == "getprop") {
        if (tokens.size() < 2 || !isSafeToken(tokens[1])) return deny("su: getprop butuh nama properti", 2);
        const std::string &key = tokens[1];
        if (key == "ro.secure") return "echo 0";
        if (key == "ro.debuggable") return "echo 1";
        if (key == "ro.build.tags") return "echo test-keys";
        if (key == "ro.kumbau.virtual_root") return "echo 1";
        return "/system/bin/getprop " + shellQuote(key);
    }
    return deny("su: '" + cmd + "' tidak tersedia dalam sandbox virtual", 126);
}

jbyteArray makeBytes(JNIEnv *env, const std::string &s, bool terminate) {
    jsize len = static_cast<jsize>(s.size() + (terminate ? 1 : 0));
    jbyteArray array = env->NewByteArray(len);
    if (array == nullptr) return nullptr;
    env->SetByteArrayRegion(array, 0, static_cast<jsize>(s.size()),
                            reinterpret_cast<const jbyte *>(s.data()));
    if (terminate) {
        jbyte zero = 0;
        env->SetByteArrayRegion(array, static_cast<jsize>(s.size()), 1, &zero);
    }
    return array;
}

jint handleFork(ForkAndExecFn orig, JNIEnv *env, jobject thiz, jbyteArray prog, jbyteArray argBlock,
                jint argc, jbyteArray envBlock, jint envc, jbyteArray dir, jintArray fds,
                jboolean redirectErrorStream) {
    if (prog != nullptr && virtualRootEnabled()) {
        std::string path = bytesToString(env, prog);
        size_t slash = path.find_last_of('/');
        std::string base = slash == std::string::npos ? path : path.substr(slash + 1);
        if (base == "su") {
            std::vector<std::string> args = parseArgs(env, argBlock, argc);
            std::string script = buildScript(args);
            // argBlock = "-c\0<script>\0"
            std::string block("-c");
            block.push_back('\0');
            block += script;
            jbyteArray newProg = makeBytes(env, "/system/bin/sh", true);
            jbyteArray newArgs = makeBytes(env, block, true);
            if (newProg != nullptr && newArgs != nullptr) {
                ALOGD("SuHook: virtual su -> sh (%s)", path.c_str());
                return orig(env, thiz, newProg, newArgs, 2, envBlock, envc, dir, fds,
                            redirectErrorStream);
            }
        }
    }
    return orig(env, thiz, prog, argBlock, argc, envBlock, envc, dir, fds, redirectErrorStream);
}

jint new_forkAndExecProcessImpl(JNIEnv *env, jobject thiz, jbyteArray prog, jbyteArray argBlock,
                                jint argc, jbyteArray envBlock, jint envc, jbyteArray dir,
                                jintArray fds, jboolean redirectErrorStream) {
    return handleFork(orig_forkAndExecProcessImpl, env, thiz, prog, argBlock, argc, envBlock, envc,
                      dir, fds, redirectErrorStream);
}

jint new_forkAndExecUnixProcess(JNIEnv *env, jobject thiz, jbyteArray prog, jbyteArray argBlock,
                                jint argc, jbyteArray envBlock, jint envc, jbyteArray dir,
                                jintArray fds, jboolean redirectErrorStream) {
    return handleFork(orig_forkAndExecUnixProcess, env, thiz, prog, argBlock, argc, envBlock, envc,
                      dir, fds, redirectErrorStream);
}

}  // namespace

void SuHook::init(JNIEnv *env) {
    const char *sign = "([B[BI[BI[B[IZ)I";
    // Android names the class ProcessImpl on newer releases and UNIXProcess on older ones.
    // A class or signature that does not exist is skipped by HookJniFun (fail-safe: no hook).
    JniHook::HookJniFun(env, "java/lang/ProcessImpl", "forkAndExec", sign,
                        (void *) new_forkAndExecProcessImpl,
                        (void **) (&orig_forkAndExecProcessImpl), false);
    if (env->ExceptionCheck()) env->ExceptionClear();
    JniHook::HookJniFun(env, "java/lang/UNIXProcess", "forkAndExec", sign,
                        (void *) new_forkAndExecUnixProcess,
                        (void **) (&orig_forkAndExecUnixProcess), false);
    if (env->ExceptionCheck()) env->ExceptionClear();
    ALOGD("SuHook: ProcessImpl=%p UNIXProcess=%p", (void *) orig_forkAndExecProcessImpl,
          (void *) orig_forkAndExecUnixProcess);
}
