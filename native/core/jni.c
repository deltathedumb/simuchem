/* JNI bridge for vitra.core.Native. Arrays are copied in, the C side works on private copies,
 * and results are copied back only when the operation succeeds, so a failed operation never
 * leaves a half-changed sample behind. Calls are serialized by the Java side. */
#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include "../include/vitra.h"

const char *vitra_boot(const char *simDir, int safeMode);
const char *vitra_catalog(void);
const char *vitra_error(void);
int vitra_call(int op, double **vs, int nv, const double *P, int np, double *out, int outCap, int *outLen);
extern char vitra_notes[32768];

static double outBuf[1 << 17];

JNIEXPORT jstring JNICALL Java_vitra_core_Native_boot(JNIEnv *env, jclass cls, jstring dir, jboolean safe) {
  (void)cls;
  const char *d = (*env)->GetStringUTFChars(env, dir, NULL);
  const char *err = vitra_boot(d, safe);
  (*env)->ReleaseStringUTFChars(env, dir, d);
  return err ? (*env)->NewStringUTF(env, err) : NULL;
}
JNIEXPORT jstring JNICALL Java_vitra_core_Native_catalog(JNIEnv *env, jclass cls) { (void)cls; return (*env)->NewStringUTF(env, vitra_catalog()); }
JNIEXPORT jstring JNICALL Java_vitra_core_Native_takeNotes(JNIEnv *env, jclass cls) {
  (void)cls; jstring s = (*env)->NewStringUTF(env, vitra_notes); vitra_notes[0] = 0; return s;
}
JNIEXPORT jdoubleArray JNICALL Java_vitra_core_Native_call(JNIEnv *env, jclass cls, jint op, jobjectArray vs, jdoubleArray params) {
  (void)cls;
  int nv = vs ? (*env)->GetArrayLength(env, vs) : 0;
  if (nv > 40) nv = 40;
  double *bufs[40]; int lens[40]; jdoubleArray arrs[40];
  for (int i = 0; i < nv; i++) {
    arrs[i] = (jdoubleArray)(*env)->GetObjectArrayElement(env, vs, i);
    lens[i] = (*env)->GetArrayLength(env, arrs[i]);
    int n = lens[i] > PSIZE ? lens[i] : PSIZE;
    bufs[i] = calloc(n, sizeof(double));
    (*env)->GetDoubleArrayRegion(env, arrs[i], 0, lens[i], bufs[i]);
  }
  int np = params ? (*env)->GetArrayLength(env, params) : 0;
  double *p = calloc(np + 64, sizeof(double));
  if (np) (*env)->GetDoubleArrayRegion(env, params, 0, np, p);
  int outLen = 0;
  size_t notesBefore = strlen(vitra_notes);
  int err = vitra_call(op, bufs, nv, p, np, outBuf, (int)(sizeof outBuf / sizeof *outBuf), &outLen);
  jdoubleArray result = NULL;
  if (!err) {
    for (int i = 0; i < nv; i++) (*env)->SetDoubleArrayRegion(env, arrs[i], 0, lens[i], bufs[i]);
    result = (*env)->NewDoubleArray(env, outLen);
    (*env)->SetDoubleArrayRegion(env, result, 0, outLen, outBuf);
  } else vitra_notes[notesBefore] = 0;   /* drop notes from the failed operation */
  for (int i = 0; i < nv; i++) { free(bufs[i]); (*env)->DeleteLocalRef(env, arrs[i]); }
  free(p);
  if (err) {
    jclass ex = (*env)->FindClass(env, "vitra/core/VitraException");
    (*env)->ThrowNew(env, ex, vitra_error());
  }
  return result;
}
