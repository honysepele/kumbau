#ifndef BLACKBOX_SUHOOK_H
#define BLACKBOX_SUHOOK_H

#include <jni.h>

/**
 * Virtual `su` for guest apps.
 *
 * Intercepts the JNI process launcher behind Runtime.exec / ProcessBuilder.start. When a guest
 * asks to run `su`, and the host app has switched Virtual Root on, the launch is rewritten to
 * `/system/bin/sh -c '<canned output>'`. The real `su` of the phone is never executed, no uid
 * change happens and no real privilege is gained: the guest only receives emulated answers.
 */
class SuHook {
public:
    static void init(JNIEnv *env);
};

#endif
