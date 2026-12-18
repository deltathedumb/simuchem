#ifndef VITRA_WIN_LOCALE_H
#define VITRA_WIN_LOCALE_H
/* Numbers are always formatted and parsed in the "C" locale, whatever the host process sets. */
typedef struct __crt_locale_pointers *_locale_t;
__declspec(dllimport) _locale_t _create_locale(int category, const char *name);
static inline _locale_t vitra_c_locale(void) { static _locale_t l; if (!l) l = _create_locale(0 /* LC_ALL */, "C"); return l; }
#endif
