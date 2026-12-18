/* Minimal UCRT (ucrtbase.dll) declarations for cross-compiling Vitra with clang. */
#ifndef VITRA_WIN_STDLIB_H
#define VITRA_WIN_STDLIB_H
#include <stddef.h>
#include "_vlocale.h"
__declspec(dllimport) void *malloc(size_t);
__declspec(dllimport) void *calloc(size_t, size_t);
__declspec(dllimport) void *realloc(void *, size_t);
__declspec(dllimport) void free(void *);
__declspec(dllimport) void qsort(void *, size_t, size_t, int (*)(const void *, const void *));
__declspec(dllimport) __attribute__((noreturn)) void abort(void);
__declspec(dllimport) long strtol(const char *, char **, int);
__declspec(dllimport) char *getenv(const char *);
__declspec(dllimport) double _strtod_l(const char *, char **, _locale_t);
static inline double vitra_strtod(const char *s, char **e) { return _strtod_l(s, e, vitra_c_locale()); }
#define strtod vitra_strtod
static inline double atof(const char *s) { return vitra_strtod(s, 0); }
static inline int atoi(const char *s) { return (int)strtol(s, 0, 10); }
static inline int vitra_abs(int x) { return x < 0 ? -x : x; }
#define abs vitra_abs
#endif
