#ifndef VITRA_WIN_SETJMP_H
#define VITRA_WIN_SETJMP_H
/* Plain register save/restore (win/shim.S), without SEH unwinding: only C frames are crossed. */
typedef __attribute__((aligned(16))) unsigned long long jmp_buf[32];
int vitra_setjmp(jmp_buf) __attribute__((returns_twice));
__attribute__((noreturn)) void vitra_longjmp(jmp_buf, int);
#define setjmp(b) vitra_setjmp(b)
#define longjmp(b, v) vitra_longjmp(b, v)
#endif
