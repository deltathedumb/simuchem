#ifndef VITRA_WIN_WINDOWS_H
#define VITRA_WIN_WINDOWS_H
/* Only the kernel32 calls core's loader uses. */
typedef void *HANDLE, *HMODULE; typedef unsigned long DWORD; typedef int BOOL; typedef unsigned int UINT;
typedef unsigned short WCHAR; typedef void (*FARPROC)(void);
typedef struct { DWORD lo, hi; } FILETIME;
typedef struct { DWORD dwFileAttributes; FILETIME c, a, w; DWORD nFileSizeHigh, nFileSizeLow, r0, r1; WCHAR cFileName[260]; WCHAR cAlternateFileName[14]; } WIN32_FIND_DATAW;
#define INVALID_HANDLE_VALUE ((HANDLE)(long long)-1)
#define CP_UTF8 65001
#define LOAD_WITH_ALTERED_SEARCH_PATH 0x00000008
__declspec(dllimport) HMODULE LoadLibraryExW(const WCHAR *, HANDLE, DWORD);
__declspec(dllimport) FARPROC GetProcAddress(HMODULE, const char *);
__declspec(dllimport) BOOL FreeLibrary(HMODULE);
__declspec(dllimport) HANDLE FindFirstFileW(const WCHAR *, WIN32_FIND_DATAW *);
__declspec(dllimport) DWORD GetFileAttributesW(const WCHAR *);
#define FILE_ATTRIBUTE_DIRECTORY 0x10
#define INVALID_FILE_ATTRIBUTES ((DWORD)-1)
__declspec(dllimport) BOOL FindNextFileW(HANDLE, WIN32_FIND_DATAW *);
__declspec(dllimport) BOOL FindClose(HANDLE);
__declspec(dllimport) int MultiByteToWideChar(UINT, DWORD, const char *, int, WCHAR *, int);
__declspec(dllimport) int WideCharToMultiByte(UINT, DWORD, const WCHAR *, int, char *, int, const char *, BOOL *);
#endif
