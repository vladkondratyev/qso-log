#include <jni.h>
#include <stdio.h>
#include <stdlib.h>
#include "qso_ft8.h"

JNIEXPORT jobjectArray JNICALL Java_ru_r3xed_qsolog_ft8_Ft8Native_decode(JNIEnv* env, jobject self, jfloatArray sound, jboolean ft4)
{
    static qso_decode_t d[100];
    jfloat* s = (*env)->GetFloatArrayElements(env, sound, NULL);
    if (!s) return NULL;
    int n = qso_ft8_decode(s, (*env)->GetArrayLength(env, sound), ft4, d, 100);
    (*env)->ReleaseFloatArrayElements(env, sound, s, JNI_ABORT);
    jobjectArray out = (*env)->NewObjectArray(env, n, (*env)->FindClass(env, "java/lang/String"), NULL);
    for (int i = 0; out && i < n; ++i) {
        char line[96];
        snprintf(line, sizeof(line), "%d\t%d\t%d\t%s", d[i].snr, (int)(d[i].dt * 1000), (int)(d[i].freq + 0.5f), d[i].text);
        // The library's text is plain ASCII; anything else would not be a Java string.
        for (char* p = line; *p; ++p) if ((unsigned char)*p > 126) *p = '?';
        jstring t = (*env)->NewStringUTF(env, line);
        (*env)->SetObjectArrayElement(env, out, i, t);
        (*env)->DeleteLocalRef(env, t);
    }
    return out;
}

JNIEXPORT jfloatArray JNICALL Java_ru_r3xed_qsolog_ft8_Ft8Native_encode(JNIEnv* env, jobject self, jstring text, jfloat f0, jboolean ft4, jint rate)
{
    const char* t = (*env)->GetStringUTFChars(env, text, NULL);
    if (!t) return NULL;
    float* s = NULL;
    int n = qso_ft8_encode(t, f0, ft4, rate, &s);
    (*env)->ReleaseStringUTFChars(env, text, t);
    if (!n) return NULL;
    jfloatArray out = (*env)->NewFloatArray(env, n);
    if (out) (*env)->SetFloatArrayRegion(env, out, 0, n, s);
    free(s);
    return out;
}
