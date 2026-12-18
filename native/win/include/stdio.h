#ifndef VITRA_WIN_STDIO_H
#define VITRA_WIN_STDIO_H
#include <stddef.h>
#include <stdarg.h>
#include "_vlocale.h"
typedef struct _iobuf { void *p; } FILE;
__declspec(dllimport) FILE *__acrt_iob_func(unsigned);
#define stdout (__acrt_iob_func(1))
#define stderr (__acrt_iob_func(2))
__declspec(dllimport) int __stdio_common_vsprintf(unsigned long long, char *, size_t, const char *, _locale_t, va_list);
__declspec(dllimport) int __stdio_common_vfprintf(unsigned long long, FILE *, const char *, _locale_t, va_list);
#define VITRA_SNPRINTF_STANDARD 2ULL
static inline int vsnprintf(char *b, size_t n, const char *f, va_list a) {
  int r = __stdio_common_vsprintf(VITRA_SNPRINTF_STANDARD, b, n, f, vitra_c_locale(), a); return r < 0 ? -1 : r; }
static inline int snprintf(char *b, size_t n, const char *f, ...) { va_list a; va_start(a, f); int r = vsnprintf(b, n, f, a); va_end(a); return r; }
static inline int vsprintf(char *b, const char *f, va_list a) {
  int r = __stdio_common_vsprintf(0, b, (size_t)-1, f, vitra_c_locale(), a); return r < 0 ? -1 : r; }
static inline int sprintf(char *b, const char *f, ...) { va_list a; va_start(a, f); int r = vsprintf(b, f, a); va_end(a); return r; }
static inline int vfprintf(FILE *s, const char *f, va_list a) { return __stdio_common_vfprintf(0, s, f, vitra_c_locale(), a); }
static inline int fprintf(FILE *s, const char *f, ...) { va_list a; va_start(a, f); int r = vfprintf(s, f, a); va_end(a); return r; }
static inline int printf(const char *f, ...) { va_list a; va_start(a, f); int r = vfprintf(stdout, f, a); va_end(a); return r; }
#endif
